package dev.kbd01.ime.ui.keyboard

import android.view.inputmethod.InlineSuggestion
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.kbd01.ime.data.db.ClipboardPreview
import dev.kbd01.ime.data.db.SnippetEntity
import dev.kbd01.ime.data.prefs.KbdSettings
import dev.kbd01.ime.data.prefs.OneHandedMode
import dev.kbd01.ime.data.prefs.ToolbarSlot
import dev.kbd01.ime.engine.AppContextMode
import dev.kbd01.ime.engine.InlineEvaluator
import dev.kbd01.ime.engine.SelectionTransform
import dev.kbd01.ime.mods.BuiltInMods
import dev.kbd01.ime.mods.LayoutMod
import dev.kbd01.ime.mods.MacroDef
import dev.kbd01.ime.mods.ThemeMod
import dev.kbd01.ime.ui.theme.DotMatrixBackground
import dev.kbd01.ime.ui.theme.JetBrainsMonoFontFamily
import dev.kbd01.ime.ui.theme.KbdPalette
import dev.kbd01.ime.ui.theme.KbdTheme
import dev.kbd01.ime.ui.theme.LocalKbdPalette
import dev.kbd01.ime.ui.theme.LocalLegendFont
import kotlinx.coroutines.flow.StateFlow

@Immutable
data class SuggestionBarState(
    val suggestions: List<String> = emptyList(),
    val calcResult: InlineEvaluator.EvalResult? = null,
    val restoreAvailableCount: Int = 0,
    val inlineAutofill: List<InlineSuggestion> = emptyList(),
    val selectedStatsLabel: String = "",
    val hasSelection: Boolean = false,
    val hasNextTabStop: Boolean = false,
    val swipePreviewCount: Int = 0,
)

@Immutable
data class KeyboardGridState(
    val layer: KeyboardLayer = KeyboardLayer.ALPHA,
    val shiftState: ShiftState = ShiftState.OFF,
    val activePanel: ActivePanel = ActivePanel.KEYS,
    val cursorMode: CursorControlMode = CursorControlMode.TRACKPAD,
    val selectMode: Boolean = false,
    val ctrlSticky: Boolean = false,
    val appContext: AppContextMode = AppContextMode.DEFAULT,
    val imeActionLabel: String = "↵",
    val canUndo: Boolean = false,
    val canRedo: Boolean = false,
    val scratchpadText: String = "",
    val scratchpadCaptureTyping: Boolean = false,
    val isVisible: Boolean = true,
)

@Composable
fun KeyboardRoot(
    settings: KbdSettings,
    activeLayoutMod: LayoutMod,
    activeThemeMod: ThemeMod?,
    activeMacros: List<MacroDef>,
    suggestionStateFlow: StateFlow<SuggestionBarState>,
    gridStateFlow: StateFlow<KeyboardGridState>,
    clipboardPreviews: List<ClipboardPreview>,
    snippets: List<SnippetEntity>,
    onDownFeedback: (Boolean, String) -> Unit,
    onChar: (String) -> Unit,
    onBackspace: () -> Unit,
    onShiftTap: () -> Unit,
    onLayerChange: (KeyboardLayer) -> Unit,
    onSpace: () -> Unit,
    onEnter: () -> Unit,
    onCustomAction: (String) -> Unit,
    onToolbarSlot: (ToolbarSlot) -> Unit,
    onSelectPanel: (ActivePanel) -> Unit,
    onCursorModeChange: (CursorControlMode) -> Unit,
    onToggleSelectMode: () -> Unit,
    onMoveCursor: (Int) -> Unit,
    onContextAction: (Int) -> Unit,
    onSpaceScrubDelta: (Float) -> Unit,
    onSpaceScrubEnd: () -> Unit,
    onSpaceSwipeUp: () -> Unit,
    onSwipeBackspaceTravel: (Float) -> Unit,
    onSwipeBackspaceEnd: () -> Unit,
    onRestoreSwipeDelete: () -> Unit,
    onPickSuggestion: (String) -> Unit,
    onAcceptCalc: (InlineEvaluator.EvalResult) -> Unit,
    onSelectionTransform: (SelectionTransform) -> Unit,
    onNextTabStop: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenVault: () -> Unit,
    onSetOneHanded: (OneHandedMode) -> Unit,
    onPasteClip: (Long, Boolean) -> Unit,
    onEditClip: (Long) -> Unit,
    onTogglePinClip: (Long, Boolean) -> Unit,
    onDeleteClip: (Long) -> Unit,
    onInsertSnippet: (String) -> Unit,
    onRunMacro: (MacroDef) -> Unit,
    onToggleScratchpadCapture: () -> Unit,
    onPasteScratchpad: () -> Unit,
    onClearScratchpad: () -> Unit,
    onSpecialKey: (String) -> Unit,
    onPasteUrlClean: () -> Unit,
) {
    val gridState by gridStateFlow.collectAsState()
    var tooltipText by remember { mutableStateOf<String?>(null) }

    KbdTheme(settings = settings, activeThemeMod = activeThemeMod) {
        val palette = LocalKbdPalette.current
        // Single source of truth computed ONCE — ZERO lift across QWERTY, Symbols 1, Symbols 2, and all panels!
        val lockedBodyHeightDp = remember(settings, activeLayoutMod.rows.size) {
            KeyboardLayoutMath.bodyHeightDp(settings, activeLayoutMod.rows.size)
        }
        val lockedTotalHeightDp = remember(settings, activeLayoutMod.rows.size) {
            KeyboardLayoutMath.totalKeyboardHeightDp(settings, activeLayoutMod.rows.size)
        }

        DotMatrixBackground(
            palette = palette,
            animateMesh = gridState.isVisible,
            modifier = Modifier.fillMaxWidth(),
        ) {
            // Single navigationBarsPadding() applied ONCE on the outermost IME container
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .height(lockedTotalHeightDp.dp),
            ) {
                // 1. Locked 38dp Toolbar with sharp vector icons, micro-labels, and tooltips
                TopStrip(
                    slots = settings.toolbarSlots,
                    toolbarStyle = settings.toolbarStyle,
                    palette = palette,
                    activePanel = gridState.activePanel,
                    canUndo = gridState.canUndo,
                    canRedo = gridState.canRedo,
                    incognito = settings.incognitoEnabled,
                    ctrlLatched = gridState.ctrlSticky,
                    onSlotClick = onToolbarSlot,
                    onSlotTooltip = { tooltipText = it },
                    onOpenSettings = onOpenSettings,
                )

                // 2. Locked 42dp Suggestion / Calc / Restore / Autofill / Tooltip / Context Strip
                SuggestionBarSlot(
                    suggestionStateFlow = suggestionStateFlow,
                    tooltipText = tooltipText,
                    appContext = gridState.appContext,
                    ctrlSticky = gridState.ctrlSticky,
                    palette = palette,
                    onPickSuggestion = onPickSuggestion,
                    onAcceptCalc = onAcceptCalc,
                    onSelectionTransform = onSelectionTransform,
                    onNextTabStop = onNextTabStop,
                    onRestoreSwipeDelete = onRestoreSwipeDelete,
                    onSpecialKey = onSpecialKey,
                    onPasteUrlClean = onPasteUrlClean,
                )

                // 3. SINGLE LOCKED FIXED-HEIGHT CONTAINER FOR EVERY LAYER & PANEL (ZERO-LIFT LOCK)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(lockedBodyHeightDp.dp),
                ) {
                    Crossfade(
                        targetState = gridState.activePanel,
                        animationSpec = tween(durationMillis = 110),
                        label = "panelCrossfade",
                    ) { panel ->
                        when (panel) {
                            ActivePanel.KEYS -> {
                                OneHandedFrame(
                                    mode = settings.oneHandedMode,
                                    palette = palette,
                                    onSetMode = onSetOneHanded,
                                    onOpenCursor = { onSelectPanel(ActivePanel.CURSOR) },
                                    onOpenClipboard = { onSelectPanel(ActivePanel.CLIPBOARD) },
                                ) {
                                    KeyboardKeysGrid(
                                        palette = palette,
                                        layoutMod = activeLayoutMod,
                                        layer = gridState.layer,
                                        shiftState = gridState.shiftState,
                                        ctrlLatched = gridState.ctrlSticky,
                                        showNumberRow = settings.numberRowEnabled,
                                        showLongPressHints = settings.showLongPressHints,
                                        keyPopupPreviewEnabled = settings.keyPopupPreviewEnabled,
                                        imeActionLabel = gridState.imeActionLabel,
                                        longPressDelayMs = settings.longPressDelayMs,
                                        backspaceRepeatMs = settings.backspaceRepeatMs,
                                        lockedHeightDp = lockedBodyHeightDp,
                                        onDownFeedback = onDownFeedback,
                                        onChar = onChar,
                                        onBackspace = onBackspace,
                                        onShiftTap = onShiftTap,
                                        onLayerChange = onLayerChange,
                                        onSpace = onSpace,
                                        onEnter = onEnter,
                                        onCustomAction = onCustomAction,
                                        onSpaceScrubDelta = onSpaceScrubDelta,
                                        onSpaceScrubEnd = onSpaceScrubEnd,
                                        onSpaceSwipeUp = onSpaceSwipeUp,
                                        onSwipeBackspaceTravel = if (settings.swipeBackspaceEnabled) onSwipeBackspaceTravel else null,
                                        onSwipeBackspaceEnd = if (settings.swipeBackspaceEnabled) onSwipeBackspaceEnd else null,
                                    )
                                }
                            }

                            ActivePanel.CURSOR -> CursorPanel(
                                palette = palette,
                                height = lockedBodyHeightDp.dp,
                                mode = gridState.cursorMode,
                                selectMode = gridState.selectMode,
                                sensitivity = settings.trackpadSensitivity,
                                onModeChange = onCursorModeChange,
                                onToggleSelect = onToggleSelectMode,
                                onMoveLeft = { onMoveCursor(android.view.KeyEvent.KEYCODE_DPAD_LEFT) },
                                onMoveRight = { onMoveCursor(android.view.KeyEvent.KEYCODE_DPAD_RIGHT) },
                                onMoveUp = { onMoveCursor(android.view.KeyEvent.KEYCODE_DPAD_UP) },
                                onMoveDown = { onMoveCursor(android.view.KeyEvent.KEYCODE_DPAD_DOWN) },
                                onCopy = { onContextAction(android.R.id.copy) },
                                onCut = { onContextAction(android.R.id.cut) },
                                onPaste = { onContextAction(android.R.id.paste) },
                                onSelectAll = { onContextAction(android.R.id.selectAll) },
                                onBackToKeys = { onSelectPanel(ActivePanel.KEYS) },
                            )

                            ActivePanel.CLIPBOARD -> ClipboardPanel(
                                items = clipboardPreviews,
                                palette = palette,
                                height = lockedBodyHeightDp.dp,
                                onPaste = onPasteClip,
                                onEdit = onEditClip,
                                onTogglePin = onTogglePinClip,
                                onDelete = onDeleteClip,
                                onBackToKeys = { onSelectPanel(ActivePanel.KEYS) },
                            )

                            ActivePanel.SNIPPETS -> SnippetsPanel(
                                snippets = snippets,
                                palette = palette,
                                height = lockedBodyHeightDp.dp,
                                onInsert = onInsertSnippet,
                                onOpenVault = onOpenVault,
                                onBackToKeys = { onSelectPanel(ActivePanel.KEYS) },
                            )

                            ActivePanel.MACROS -> MacrosPanel(
                                macros = activeMacros,
                                palette = palette,
                                height = lockedBodyHeightDp.dp,
                                onRunMacro = onRunMacro,
                                onBackToKeys = { onSelectPanel(ActivePanel.KEYS) },
                            )

                            ActivePanel.SCRATCHPAD -> {
                                if (gridState.scratchpadCaptureTyping) {
                                    Column(modifier = Modifier.fillMaxSize()) {
                                        val padH = 78f
                                        ScratchpadPanel(
                                            text = gridState.scratchpadText,
                                            captureTyping = true,
                                            palette = palette,
                                            height = padH.dp,
                                            onToggleCapture = onToggleScratchpadCapture,
                                            onPasteToApp = onPasteScratchpad,
                                            onClear = onClearScratchpad,
                                            onBackToKeys = { onSelectPanel(ActivePanel.KEYS) },
                                        )
                                        KeyboardKeysGrid(
                                            palette = palette,
                                            layoutMod = BuiltInMods.qwertyLayout,
                                            layer = gridState.layer,
                                            shiftState = gridState.shiftState,
                                            showNumberRow = false,
                                            showLongPressHints = false,
                                            keyPopupPreviewEnabled = false,
                                            imeActionLabel = "↵",
                                            longPressDelayMs = settings.longPressDelayMs,
                                            backspaceRepeatMs = settings.backspaceRepeatMs,
                                            lockedHeightDp = (lockedBodyHeightDp - padH).coerceAtLeast(130f),
                                            onDownFeedback = onDownFeedback,
                                            onChar = onChar,
                                            onBackspace = onBackspace,
                                            onShiftTap = onShiftTap,
                                            onLayerChange = onLayerChange,
                                            onSpace = onSpace,
                                            onEnter = onEnter,
                                        )
                                    }
                                } else {
                                    ScratchpadPanel(
                                        text = gridState.scratchpadText,
                                        captureTyping = false,
                                        palette = palette,
                                        height = lockedBodyHeightDp.dp,
                                        onToggleCapture = onToggleScratchpadCapture,
                                        onPasteToApp = onPasteScratchpad,
                                        onClear = onClearScratchpad,
                                        onBackToKeys = { onSelectPanel(ActivePanel.KEYS) },
                                    )
                                }
                            }
                        }
                    }
                }

                // 4. Exact Bottom Chin Padding
                if (settings.bottomChinPaddingDp > 0.1f) {
                    Spacer(modifier = Modifier.height(settings.bottomChinPaddingDp.dp))
                }
            }
        }
    }
}

@Composable
private fun SuggestionBarSlot(
    suggestionStateFlow: StateFlow<SuggestionBarState>,
    tooltipText: String?,
    appContext: AppContextMode,
    ctrlSticky: Boolean,
    palette: KbdPalette,
    onPickSuggestion: (String) -> Unit,
    onAcceptCalc: (InlineEvaluator.EvalResult) -> Unit,
    onSelectionTransform: (SelectionTransform) -> Unit,
    onNextTabStop: () -> Unit,
    onRestoreSwipeDelete: () -> Unit,
    onSpecialKey: (String) -> Unit,
    onPasteUrlClean: () -> Unit,
) {
    val state by suggestionStateFlow.collectAsState()
    val legendFont = LocalLegendFont.current

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(KeyboardLayoutMath.SUGGESTION_BAR_HEIGHT_DP.dp)
            .background(palette.surface.copy(alpha = if (palette.isGlass) 0.55f else 0.94f))
            .drawWithCache {
                val c = palette.keyBorder.copy(alpha = 0.7f)
                val sw = 0.75.dp.toPx()
                onDrawBehind {
                    drawLine(c, Offset(0f, size.height - 0.5f), Offset(size.width, size.height - 0.5f), sw)
                }
            }
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        when {
            tooltipText != null -> {
                // Sleek floating dark tooltip pill on toolbar long-press
                val tipShape = RoundedCornerShape(12.dp)
                Box(
                    modifier = Modifier
                        .clip(tipShape)
                        .background(palette.keyPressedBg)
                        .border(0.75.dp, palette.ledAccent.copy(alpha = 0.8f), tipShape)
                        .padding(horizontal = 12.dp, vertical = 5.dp),
                ) {
                    Text(
                        text = tooltipText,
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 11.sp,
                        color = palette.textPrimary,
                        maxLines = 1,
                    )
                }
            }

            state.inlineAutofill.isNotEmpty() -> {
                AutofillChipRow(suggestions = state.inlineAutofill)
            }

            state.swipePreviewCount > 0 -> {
                HighlightChip("DEL ${state.swipePreviewCount}W · SLIDE → CANCEL", palette) {}
            }

            state.hasSelection -> {
                Text(
                    text = state.selectedStatsLabel,
                    fontFamily = legendFont,
                    fontWeight = FontWeight.Bold,
                    fontSize = 9.sp,
                    color = palette.ledAccent,
                    modifier = Modifier.padding(end = 2.dp),
                )
                SelectionTransform.entries.forEach { t ->
                    ContextChip(t.label, false, palette) { onSelectionTransform(t) }
                }
            }

            state.hasNextTabStop -> {
                HighlightChip("NEXT →", palette, onNextTabStop)
                state.suggestions.forEachIndexed { idx, word ->
                    SuggestionPill(word, idx == 0, palette) { onPickSuggestion(word) }
                }
            }

            state.restoreAvailableCount > 0 -> {
                HighlightChip("RESTORE (${state.restoreAvailableCount}W)", palette, onRestoreSwipeDelete)
            }

            state.calcResult != null -> {
                val r = state.calcResult!!
                HighlightChip("CALC: ${r.displayResult}", palette) { onAcceptCalc(r) }
            }

            state.suggestions.isNotEmpty() -> {
                state.suggestions.forEachIndexed { idx, word ->
                    SuggestionPill(word, idx == 0, palette) { onPickSuggestion(word) }
                }
            }

            appContext == AppContextMode.TERMINAL_CODE -> {
                listOf("ESC", "TAB", "CTRL", "/", "{", "}", "|", "~", "-", "_").forEach { key ->
                    ContextChip(key, key == "CTRL" && ctrlSticky, palette) { onSpecialKey(key) }
                }
            }

            appContext == AppContextMode.BROWSER_URL -> {
                listOf("/", ".com", ".in", ".org", "https://", "-").forEach { key ->
                    ContextChip(key, false, palette) { onSpecialKey(key) }
                }
                ContextChip("PASTE CLEAN", true, palette, onPasteUrlClean)
            }

            else -> {
                Text(
                    text = "MONOKEY",
                    fontFamily = legendFont,
                    fontSize = 9.sp,
                    letterSpacing = 2.sp,
                    color = palette.textMuted.copy(alpha = 0.45f),
                )
            }
        }
    }
}

@Composable
private fun SuggestionPill(word: String, isPrimary: Boolean, palette: KbdPalette, onClick: () -> Unit) {
    val shape = RoundedCornerShape(6.dp)
    Box(
        modifier = Modifier
            .height(27.dp)
            .clip(shape)
            .background(if (isPrimary) palette.ledAccent.copy(alpha = 0.14f) else palette.surfaceAlt)
            .border(0.75.dp, if (isPrimary) palette.ledAccent.copy(alpha = 0.7f) else palette.keyBorder, shape)
            .pointerInput(word, onClick) { detectTapGestures { onClick() } }
            .padding(horizontal = 11.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = word,
            fontFamily = JetBrainsMonoFontFamily,
            fontWeight = if (isPrimary) FontWeight.SemiBold else FontWeight.Normal,
            fontSize = 12.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            color = if (isPrimary) palette.textPrimary else palette.textSecondary,
        )
    }
}

@Composable
private fun HighlightChip(label: String, palette: KbdPalette, onClick: () -> Unit) {
    val legendFont = LocalLegendFont.current
    val shape = RoundedCornerShape(6.dp)
    Box(
        modifier = Modifier
            .height(27.dp)
            .clip(shape)
            .background(palette.ledAccent)
            .pointerInput(label, onClick) { detectTapGestures { onClick() } }
            .padding(horizontal = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, fontFamily = legendFont, fontWeight = FontWeight.Bold, fontSize = 10.sp, maxLines = 1, color = palette.background)
    }
}

@Composable
private fun ContextChip(label: String, active: Boolean, palette: KbdPalette, onClick: () -> Unit) {
    val legendFont = LocalLegendFont.current
    val shape = RoundedCornerShape(6.dp)
    Box(
        modifier = Modifier
            .height(27.dp)
            .clip(shape)
            .background(if (active) palette.ledAccent.copy(alpha = 0.2f) else palette.surfaceAlt)
            .border(0.75.dp, if (active) palette.ledAccent else palette.keyBorder, shape)
            .pointerInput(label, onClick) { detectTapGestures { onClick() } }
            .padding(horizontal = 9.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, fontFamily = legendFont, fontWeight = FontWeight.Bold, fontSize = 10.sp, color = if (active) palette.ledAccent else palette.textPrimary)
    }
}
