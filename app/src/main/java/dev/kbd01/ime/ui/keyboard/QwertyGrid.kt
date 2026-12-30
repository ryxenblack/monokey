package dev.kbd01.ime.ui.keyboard

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.kbd01.ime.mods.BuiltInMods
import dev.kbd01.ime.mods.LayoutKey
import dev.kbd01.ime.mods.LayoutMod
import dev.kbd01.ime.ui.theme.KbdPalette
import dev.kbd01.ime.ui.theme.LocalLegendFont
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs

private val NUMBER_ROW = listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "0")
private val SYM1_ROW_1 = listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "0")
private val SYM1_ROW_2 = listOf("@", "#", "$", "_", "&", "-", "+", "(", ")", "/")
private val SYM1_ROW_3 = listOf("*", "\"", "'", ":", ";", "!", "?")
private val SYM2_ROW_1 = listOf("~", "`", "|", "•", "√", "π", "÷", "×", "¶", "△")
private val SYM2_ROW_2 = listOf("£", "¢", "€", "¥", "^", "°", "=", "{", "}", "\\")
private val SYM2_ROW_3 = listOf("%", "©", "®", "™", "✓", "[", "]")

private val KEY_ALTERNATES: Map<String, List<String>> = mapOf(
    "e" to listOf("è", "é", "ê", "ë", "3"),
    "a" to listOf("à", "á", "â", "ä", "æ", "@"),
    "o" to listOf("ò", "ó", "ô", "ö", "9"),
    "u" to listOf("ù", "ú", "û", "ü", "7"),
    "i" to listOf("ì", "í", "î", "ï", "8"),
    "n" to listOf("ñ", "!"),
    "c" to listOf("ç", "'"),
    "." to listOf(",", "?", "!", ":", ";", "-", "/", "@", "_"),
)

/**
 * Zero-lift, zero-lag key grid filling the EXACT locked `lockedHeightDp` across
 * QWERTY, Symbols 1, Symbols 2, Dev Compact (5-row), and Writer's Deck (5-row).
 * Computes floating key preview anchors mathematically — zero `onGloballyPositioned` calls!
 */
@Composable
fun KeyboardKeysGrid(
    palette: KbdPalette,
    layoutMod: LayoutMod = BuiltInMods.qwertyLayout,
    layer: KeyboardLayer,
    shiftState: ShiftState,
    ctrlLatched: Boolean = false,
    showNumberRow: Boolean,
    showLongPressHints: Boolean = true,
    keyPopupPreviewEnabled: Boolean = true,
    imeActionLabel: String,
    longPressDelayMs: Int = 320,
    backspaceRepeatMs: Int = 55,
    lockedHeightDp: Float,
    onDownFeedback: ((isSpecial: Boolean, role: String) -> Unit)? = null,
    onChar: (String) -> Unit,
    onBackspace: () -> Unit,
    onShiftTap: () -> Unit,
    onLayerChange: (KeyboardLayer) -> Unit,
    onSpace: () -> Unit,
    onEnter: () -> Unit,
    onCustomAction: ((String) -> Unit)? = null,
    onSpaceScrubDelta: ((Float) -> Unit)? = null,
    onSpaceScrubEnd: (() -> Unit)? = null,
    onSpaceSwipeUp: (() -> Unit)? = null,
    onSwipeBackspaceTravel: ((travelPx: Float) -> Unit)? = null,
    onSwipeBackspaceEnd: (() -> Unit)? = null,
) {
    val legendFont = LocalLegendFont.current
    val density = LocalDensity.current
    var alternates by remember { mutableStateOf<List<String>?>(null) }

    var previewAnchor by remember { mutableStateOf<KeyPreviewAnchor?>(null) }
    val previewAlpha = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    var previewFadeJob by remember { mutableStateOf<Job?>(null) }

    fun showPreview(label: String, centerX: Float, rowTopY: Float) {
        if (!keyPopupPreviewEnabled) return
        previewFadeJob?.cancel()
        previewAnchor = KeyPreviewAnchor(label, centerX, rowTopY)
        previewFadeJob = scope.launch { previewAlpha.snapTo(1f) }
    }

    fun hidePreview() {
        if (!keyPopupPreviewEnabled) return
        previewFadeJob?.cancel()
        previewFadeJob = scope.launch {
            previewAlpha.animateTo(0f, animationSpec = tween(durationMillis = 40))
        }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 2.dp, vertical = KeyboardLayoutMath.BODY_VERTICAL_PADDING_DP.dp),
    ) {
        val gridWidthPx = with(density) { maxWidth.toPx() }
        val gridHeightPx = with(density) { maxHeight.toPx() }

        val activeRowCount = when (layer) {
            KeyboardLayer.ALPHA -> layoutMod.rows.size + if (showNumberRow) 1 else 0
            KeyboardLayer.SYMBOLS_1, KeyboardLayer.SYMBOLS_2 -> 4
        }.coerceAtLeast(4)

        val exactRowHeightDp = KeyboardLayoutMath.rowHeightForLayerDp(
            lockedBodyHeightDp = lockedHeightDp,
            layerRowCount = activeRowCount,
            rowGapDp = palette.verticalRowGapDp,
        ).dp
        val rowPitchPx = gridHeightPx / activeRowCount.toFloat()

        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            if (showNumberRow && layer == KeyboardLayer.ALPHA) {
                Row(modifier = Modifier.fillMaxWidth()) {
                    NUMBER_ROW.forEachIndexed { idx, d ->
                        val cx = gridWidthPx * ((idx + 0.5f) / 10f)
                        KeyCap(
                            label = d,
                            palette = palette,
                            height = exactRowHeightDp,
                            showHint = showLongPressHints,
                            fontSize = (14f * palette.keyLegendScale).sp,
                            longPressDelayMs = longPressDelayMs,
                            modifier = Modifier.weight(1f),
                            onDownFeedback = { onDownFeedback?.invoke(false, "default") },
                            onPreviewShow = { showPreview(d, cx, 0f) },
                            onPreviewHide = { hidePreview() },
                            onPress = { onChar(d) },
                        )
                    }
                }
            }

            when (layer) {
                KeyboardLayer.ALPHA -> {
                    val rowStartOffset = if (showNumberRow) 1 else 0
                    layoutMod.rows.forEachIndexed { rowIdx, layoutRow ->
                        val visualRow = rowIdx + rowStartOffset
                        val rowTopY = visualRow * rowPitchPx
                        val needsStagger = rowIdx == 1 && layoutRow.keys.size == 9
                        val totalWeight = layoutRow.keys.sumOf { it.widthWeight.toDouble() }.toFloat() + if (needsStagger) 1f else 0f
                        var runningWeight = if (needsStagger) 0.5f else 0f

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (needsStagger) Spacer(modifier = Modifier.weight(0.5f))

                            layoutRow.keys.forEach { key ->
                                val keyCenterFraction = (runningWeight + key.widthWeight * 0.5f) / totalWeight
                                val cxPx = gridWidthPx * keyCenterFraction
                                runningWeight += key.widthWeight

                                RenderLayoutKey(
                                    key = key,
                                    palette = palette,
                                    rowHeight = exactRowHeightDp,
                                    shiftState = shiftState,
                                    ctrlLatched = ctrlLatched,
                                    imeActionLabel = imeActionLabel,
                                    showNumberRow = showNumberRow,
                                    showLongPressHints = showLongPressHints,
                                    longPressDelayMs = longPressDelayMs,
                                    backspaceRepeatMs = backspaceRepeatMs,
                                    modifier = Modifier.weight(key.widthWeight),
                                    onDownFeedback = onDownFeedback,
                                    onPreviewShow = { lbl -> showPreview(lbl, cxPx, rowTopY) },
                                    onPreviewHide = { hidePreview() },
                                    onChar = onChar,
                                    onBackspace = onBackspace,
                                    onShiftTap = onShiftTap,
                                    onLayerChange = onLayerChange,
                                    onSpace = onSpace,
                                    onEnter = onEnter,
                                    onCustomAction = onCustomAction,
                                    onAlternates = { alts -> alternates = alts },
                                    onSpaceScrubDelta = onSpaceScrubDelta,
                                    onSpaceScrubEnd = onSpaceScrubEnd,
                                    onSpaceSwipeUp = onSpaceSwipeUp,
                                    onSwipeBackspaceTravel = onSwipeBackspaceTravel,
                                    onSwipeBackspaceEnd = onSwipeBackspaceEnd,
                                )
                            }

                            if (needsStagger) Spacer(modifier = Modifier.weight(0.5f))
                        }
                    }
                }

                KeyboardLayer.SYMBOLS_1 -> {
                    SymbolRows(
                        row1 = SYM1_ROW_1,
                        row2 = SYM1_ROW_2,
                        row3 = SYM1_ROW_3,
                        leftSwitchLabel = "=\\<",
                        leftSwitchTarget = KeyboardLayer.SYMBOLS_2,
                        palette = palette,
                        rowHeight = exactRowHeightDp,
                        imeActionLabel = imeActionLabel,
                        longPressDelayMs = longPressDelayMs,
                        backspaceRepeatMs = backspaceRepeatMs,
                        onDownFeedback = onDownFeedback,
                        onChar = onChar,
                        onBackspace = onBackspace,
                        onLayerChange = onLayerChange,
                        onSpace = onSpace,
                        onEnter = onEnter,
                        onSpaceScrubDelta = onSpaceScrubDelta,
                        onSpaceScrubEnd = onSpaceScrubEnd,
                        onSpaceSwipeUp = onSpaceSwipeUp,
                        onSwipeBackspaceTravel = onSwipeBackspaceTravel,
                        onSwipeBackspaceEnd = onSwipeBackspaceEnd,
                    )
                }

                KeyboardLayer.SYMBOLS_2 -> {
                    SymbolRows(
                        row1 = SYM2_ROW_1,
                        row2 = SYM2_ROW_2,
                        row3 = SYM2_ROW_3,
                        leftSwitchLabel = "?123",
                        leftSwitchTarget = KeyboardLayer.SYMBOLS_1,
                        palette = palette,
                        rowHeight = exactRowHeightDp,
                        imeActionLabel = imeActionLabel,
                        longPressDelayMs = longPressDelayMs,
                        backspaceRepeatMs = backspaceRepeatMs,
                        onDownFeedback = onDownFeedback,
                        onChar = onChar,
                        onBackspace = onBackspace,
                        onLayerChange = onLayerChange,
                        onSpace = onSpace,
                        onEnter = onEnter,
                        onSpaceScrubDelta = onSpaceScrubDelta,
                        onSpaceScrubEnd = onSpaceScrubEnd,
                        onSpaceSwipeUp = onSpaceSwipeUp,
                        onSwipeBackspaceTravel = onSwipeBackspaceTravel,
                        onSwipeBackspaceEnd = onSwipeBackspaceEnd,
                    )
                }
            }
        }

        // Floating alternates popup overlays cleanly inside locked grid bounds
        alternates?.let { altList ->
            Row(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 4.dp, start = 8.dp, end = 8.dp)
                    .background(palette.surfaceAlt, RoundedCornerShape(8.dp))
                    .border(0.75.dp, palette.ledAccent, RoundedCornerShape(8.dp))
                    .padding(horizontal = 6.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                altList.forEach { ch ->
                    KeyCap(
                        label = ch,
                        palette = palette,
                        height = 34.dp,
                        showHint = false,
                        fontSize = 15.sp,
                        modifier = Modifier.width(34.dp),
                        onDownFeedback = { onDownFeedback?.invoke(false, "default") },
                        onPress = {
                            onChar(ch)
                            alternates = null
                        },
                    )
                }
                ActionMiniChip("X", enabled = true, palette = palette) { alternates = null }
            }
        }

        // Zero-lag floating key preview anchored mathematically (no onGloballyPositioned!)
        previewAnchor?.let { anchor ->
            val previewWidthPx = with(density) { 46.dp.toPx() }
            val risePx = with(density) { 54.dp.toPx() }
            Box(
                modifier = Modifier
                    .graphicsLayer {
                        alpha = previewAlpha.value
                        translationX = (anchor.centerX - previewWidthPx * 0.5f).coerceIn(4f, (gridWidthPx - previewWidthPx - 4f).coerceAtLeast(4f))
                        translationY = (anchor.rowTopY - risePx).coerceAtLeast(-risePx)
                    }
                    .width(46.dp)
                    .height(50.dp)
                    .drawWithCache {
                        val cr = CornerRadius(palette.keyCornerRadiusDp.dp.toPx(), palette.keyCornerRadiusDp.dp.toPx())
                        val stroke = Stroke(width = 1.2.dp.toPx())
                        val bg = palette.surfaceAlt
                        val accent = palette.ledAccent
                        onDrawBehind {
                            drawRoundRect(color = bg, cornerRadius = cr)
                            drawRoundRect(color = accent, cornerRadius = cr, style = stroke)
                        }
                    },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = anchor.label,
                    fontFamily = legendFont,
                    fontWeight = FontWeight.Bold,
                    fontSize = 24.sp,
                    color = palette.textPrimary,
                )
            }
        }
    }
}

@Composable
private fun RenderLayoutKey(
    key: LayoutKey,
    palette: KbdPalette,
    rowHeight: Dp,
    shiftState: ShiftState,
    ctrlLatched: Boolean = false,
    imeActionLabel: String,
    showNumberRow: Boolean,
    showLongPressHints: Boolean,
    longPressDelayMs: Int,
    backspaceRepeatMs: Int,
    modifier: Modifier,
    onDownFeedback: ((Boolean, String) -> Unit)?,
    onPreviewShow: (String) -> Unit,
    onPreviewHide: () -> Unit,
    onChar: (String) -> Unit,
    onBackspace: () -> Unit,
    onShiftTap: () -> Unit,
    onLayerChange: (KeyboardLayer) -> Unit,
    onSpace: () -> Unit,
    onEnter: () -> Unit,
    onCustomAction: ((String) -> Unit)?,
    onAlternates: (List<String>) -> Unit,
    onSpaceScrubDelta: ((Float) -> Unit)?,
    onSpaceScrubEnd: (() -> Unit)?,
    onSpaceSwipeUp: (() -> Unit)?,
    onSwipeBackspaceTravel: ((Float) -> Unit)?,
    onSwipeBackspaceEnd: (() -> Unit)?,
) {
    when (key.action.uppercase()) {
        "SHIFT" -> KeyCap(
            label = if (shiftState == ShiftState.CAPS_LOCK) "⇪" else "⇧",
            palette = palette,
            height = rowHeight,
            isFunctionKey = true,
            isActive = shiftState != ShiftState.OFF,
            showLed = shiftState == ShiftState.CAPS_LOCK,
            pulseLed = shiftState == ShiftState.CAPS_LOCK,
            fontSize = (18f * palette.keyLegendScale).sp,
            modifier = modifier,
            onDownFeedback = { onDownFeedback?.invoke(true, "enter") },
            onPress = onShiftTap,
        )

        "BACKSPACE" -> RepeatingBackspaceKey(
            palette = palette,
            height = rowHeight,
            repeatMs = backspaceRepeatMs,
            modifier = modifier,
            onDownFeedback = { onDownFeedback?.invoke(true, "backspace") },
            onBackspace = onBackspace,
            onSwipeTravel = onSwipeBackspaceTravel,
            onSwipeEnd = onSwipeBackspaceEnd,
        )

        "CTRL" -> KeyCap(
            label = key.label.ifBlank { "CTL" },
            palette = palette,
            height = rowHeight,
            isFunctionKey = true,
            isActive = ctrlLatched,
            showLed = ctrlLatched,
            pulseLed = ctrlLatched,
            modifier = modifier,
            onDownFeedback = { onDownFeedback?.invoke(true, "enter") },
            onPress = { onCustomAction?.invoke("CTRL") },
        )

        "SPACE" -> SpacebarKey(
            label = key.label.ifBlank { "MONOKEY" },
            palette = palette,
            height = rowHeight,
            modifier = modifier,
            onDownFeedback = { onDownFeedback?.invoke(true, "space") },
            onTap = onSpace,
            onScrubDelta = onSpaceScrubDelta,
            onScrubEnd = onSpaceScrubEnd,
            onSwipeUp = onSpaceSwipeUp,
        )

        "ENTER" -> KeyCap(
            label = imeActionLabel,
            palette = palette,
            height = rowHeight,
            isFunctionKey = true,
            isActive = imeActionLabel != "↵",
            fontSize = if (imeActionLabel.length > 2) (10.5f * palette.keyLegendScale).sp else (17f * palette.keyLegendScale).sp,
            modifier = modifier,
            onDownFeedback = { onDownFeedback?.invoke(true, "enter") },
            onPress = onEnter,
        )

        "SYMBOLS_1" -> KeyCap(
            label = key.label.ifBlank { "?123" },
            palette = palette,
            height = rowHeight,
            isFunctionKey = true,
            modifier = modifier,
            onDownFeedback = { onDownFeedback?.invoke(true, "enter") },
            onPress = { onLayerChange(KeyboardLayer.SYMBOLS_1) },
        )

        "SYMBOLS_2" -> KeyCap(
            label = key.label.ifBlank { "=\\<" },
            palette = palette,
            height = rowHeight,
            isFunctionKey = true,
            modifier = modifier,
            onDownFeedback = { onDownFeedback?.invoke(true, "enter") },
            onPress = { onLayerChange(KeyboardLayer.SYMBOLS_2) },
        )

        "ALPHA" -> KeyCap(
            label = key.label.ifBlank { "ABC" },
            palette = palette,
            height = rowHeight,
            isFunctionKey = true,
            modifier = modifier,
            onDownFeedback = { onDownFeedback?.invoke(true, "enter") },
            onPress = { onLayerChange(KeyboardLayer.ALPHA) },
        )

        "CURSOR_LEFT", "CURSOR_RIGHT", "UNDO", "REDO", "TRACKPAD", "SNIPPETS", "CLIPBOARD" -> KeyCap(
            label = key.label,
            palette = palette,
            height = rowHeight,
            isFunctionKey = true,
            modifier = modifier,
            onDownFeedback = { onDownFeedback?.invoke(true, "default") },
            onPress = { onCustomAction?.invoke(key.action.uppercase()) },
        )

        else -> {
            if (key.action.uppercase().startsWith("MACRO:")) {
                KeyCap(
                    label = key.label,
                    subLabel = "M",
                    showHint = showLongPressHints,
                    palette = palette,
                    height = rowHeight,
                    isFunctionKey = true,
                    showLed = true,
                    modifier = modifier,
                    onDownFeedback = { onDownFeedback?.invoke(true, "enter") },
                    onPress = { onCustomAction?.invoke(key.action) },
                )
            } else {
                val base = key.output.ifEmpty { key.label }
                val isLetter = base.length == 1 && base[0].isLetter()
                val display = if (isLetter && shiftState != ShiftState.OFF) base.uppercase() else key.label.let {
                    if (it.length == 1 && it[0].isLetter() && shiftState != ShiftState.OFF) it.uppercase() else it
                }
                val emit = if (isLetter && shiftState != ShiftState.OFF) base.uppercase() else base
                val sub = if (showNumberRow && key.longPress.length == 1 && key.longPress[0].isDigit()) null else key.longPress.takeIf { it.isNotEmpty() }
                KeyCap(
                    label = display,
                    subLabel = sub,
                    showHint = showLongPressHints,
                    palette = palette,
                    height = rowHeight,
                    longPressDelayMs = longPressDelayMs,
                    modifier = modifier,
                    onDownFeedback = { onDownFeedback?.invoke(false, "default") },
                    onPreviewShow = { onPreviewShow(display) },
                    onPreviewHide = onPreviewHide,
                    onPress = { onChar(emit) },
                    onLongPress = if (key.longPress.isNotEmpty() || KEY_ALTERNATES.containsKey(base.lowercase())) {
                        {
                            val extra = KEY_ALTERNATES[base.lowercase()]
                            if (extra != null && extra.size > 1) {
                                onAlternates(buildList {
                                    if (key.longPress.isNotEmpty()) add(key.longPress)
                                    extra.forEach { if (it != key.longPress) add(it) }
                                })
                            } else if (key.longPress.isNotEmpty()) {
                                onChar(key.longPress)
                            }
                        }
                    } else {
                        null
                    },
                )
            }
        }
    }
}

@Composable
private fun SymbolRows(
    row1: List<String>,
    row2: List<String>,
    row3: List<String>,
    leftSwitchLabel: String,
    leftSwitchTarget: KeyboardLayer,
    palette: KbdPalette,
    rowHeight: Dp,
    imeActionLabel: String,
    longPressDelayMs: Int,
    backspaceRepeatMs: Int,
    onDownFeedback: ((Boolean, String) -> Unit)?,
    onChar: (String) -> Unit,
    onBackspace: () -> Unit,
    onLayerChange: (KeyboardLayer) -> Unit,
    onSpace: () -> Unit,
    onEnter: () -> Unit,
    onSpaceScrubDelta: ((Float) -> Unit)?,
    onSpaceScrubEnd: (() -> Unit)?,
    onSpaceSwipeUp: (() -> Unit)?,
    onSwipeBackspaceTravel: ((Float) -> Unit)?,
    onSwipeBackspaceEnd: (() -> Unit)?,
) {
    Row(modifier = Modifier.fillMaxWidth()) {
        row1.forEach { ch ->
            KeyCap(ch, palette, Modifier.weight(1f), rowHeight, showHint = false, fontSize = (16f * palette.keyLegendScale).sp, longPressDelayMs = longPressDelayMs, onDownFeedback = { onDownFeedback?.invoke(false, "default") }, onPress = { onChar(ch) })
        }
    }
    Row(modifier = Modifier.fillMaxWidth()) {
        row2.forEach { ch ->
            KeyCap(ch, palette, Modifier.weight(1f), rowHeight, showHint = false, fontSize = (16f * palette.keyLegendScale).sp, longPressDelayMs = longPressDelayMs, onDownFeedback = { onDownFeedback?.invoke(false, "default") }, onPress = { onChar(ch) })
        }
    }
    Row(modifier = Modifier.fillMaxWidth()) {
        KeyCap(leftSwitchLabel, palette, Modifier.weight(1.5f), rowHeight, showHint = false, isFunctionKey = true, onDownFeedback = { onDownFeedback?.invoke(true, "enter") }, onPress = { onLayerChange(leftSwitchTarget) })
        row3.forEach { ch ->
            KeyCap(ch, palette, Modifier.weight(1f), rowHeight, showHint = false, fontSize = (16f * palette.keyLegendScale).sp, longPressDelayMs = longPressDelayMs, onDownFeedback = { onDownFeedback?.invoke(false, "default") }, onPress = { onChar(ch) })
        }
        RepeatingBackspaceKey(palette, rowHeight, backspaceRepeatMs, Modifier.weight(1.5f), { onDownFeedback?.invoke(true, "backspace") }, onBackspace, onSwipeBackspaceTravel, onSwipeBackspaceEnd)
    }
    Row(modifier = Modifier.fillMaxWidth()) {
        KeyCap("ABC", palette, Modifier.weight(1.4f), rowHeight, showHint = false, isFunctionKey = true, onDownFeedback = { onDownFeedback?.invoke(true, "enter") }, onPress = { onLayerChange(KeyboardLayer.ALPHA) })
        KeyCap(",", palette, Modifier.weight(1f), rowHeight, showHint = false, isFunctionKey = true, fontSize = 17.sp, onDownFeedback = { onDownFeedback?.invoke(false, "default") }, onPress = { onChar(",") })
        SpacebarKey("MONOKEY", palette, rowHeight, Modifier.weight(4.2f), { onDownFeedback?.invoke(true, "space") }, onSpace, onSpaceScrubDelta, onSpaceScrubEnd, onSpaceSwipeUp)
        KeyCap(".", palette, Modifier.weight(1f), rowHeight, showHint = false, isFunctionKey = true, fontSize = 17.sp, onDownFeedback = { onDownFeedback?.invoke(false, "default") }, onPress = { onChar(".") })
        KeyCap(imeActionLabel, palette, Modifier.weight(1.5f), rowHeight, showHint = false, isFunctionKey = true, isActive = imeActionLabel != "↵", onDownFeedback = { onDownFeedback?.invoke(true, "enter") }, onPress = onEnter)
    }
}

@Composable
private fun RepeatingBackspaceKey(
    palette: KbdPalette,
    height: Dp,
    repeatMs: Int,
    modifier: Modifier,
    onDownFeedback: () -> Unit,
    onBackspace: () -> Unit,
    onSwipeTravel: ((travelPx: Float) -> Unit)?,
    onSwipeEnd: (() -> Unit)?,
) {
    val scope = rememberCoroutineScope()
    val legendFont = LocalLegendFont.current
    val localDensity = LocalDensity.current
    val deadzonePx = with(localDensity) { dev.kbd01.ime.engine.SwipeBackspaceController.DEFAULT_DEADZONE_DP.dp.toPx() }
    val pressAnim = remember { Animatable(0f) }
    val halfHGap = (palette.horizontalKeyGapDp * 0.5f).dp
    val halfVGap = (palette.verticalRowGapDp * 0.5f).dp
    val cornerDp = palette.keyCornerRadiusDp

    Box(
        modifier = modifier
            .height(height + palette.verticalRowGapDp.dp)
            .pointerInput(onBackspace, onSwipeTravel, onSwipeEnd, repeatMs, deadzonePx) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val startX = down.position.x
                    var swiping = false
                    var deletedOnceOnTap = false
                    onDownFeedback()
                    scope.launch { pressAnim.animateTo(1f, animationSpec = tween(durationMillis = 45)) }

                    val repeatJob: Job = scope.launch {
                        delay(110L)
                        if (!swiping) {
                            deletedOnceOnTap = true
                            onBackspace()
                        }
                        delay(260L)
                        while (!swiping) {
                            onBackspace()
                            delay(repeatMs.toLong().coerceIn(25L, 120L))
                        }
                    }

                    while (true) {
                        val ev = awaitPointerEvent()
                        val change = ev.changes.firstOrNull { it.id == down.id }
                        if (change == null || !change.pressed) {
                            repeatJob.cancel()
                            scope.launch { pressAnim.animateTo(0f, animationSpec = tween(durationMillis = 60)) }
                            if (swiping) {
                                onSwipeEnd?.invoke()
                            } else if (!deletedOnceOnTap) {
                                onBackspace()
                            }
                            break
                        }
                        if (onSwipeTravel != null) {
                            val travelLeft = startX - change.position.x
                            if (!swiping && travelLeft > deadzonePx) {
                                swiping = true
                                repeatJob.cancel()
                            }
                            if (swiping) {
                                onSwipeTravel(travelLeft)
                                change.consume()
                            }
                        }
                    }
                }
            }
            .padding(horizontal = halfHGap, vertical = halfVGap)
            .graphicsLayer {
                val s = 1f - 0.06f * pressAnim.value
                scaleX = s
                scaleY = s
            }
            .drawWithCache {
                val cr = CornerRadius(cornerDp * density, cornerDp * density)
                val strokeW = palette.keyBorderWidthDp.coerceAtLeast(0.75f) * density
                val stroke = Stroke(width = strokeW)
                val tl = Offset(strokeW * 0.5f, strokeW * 0.5f)
                val sz = Size((size.width - strokeW).coerceAtLeast(1f), (size.height - strokeW).coerceAtLeast(1f))
                onDrawBehind {
                    val active = pressAnim.value > 0.3f
                    drawRoundRect(color = if (active) palette.keyPressedBg else palette.keyFuncBg, cornerRadius = cr)
                    drawRoundRect(color = if (active) palette.ledAccent else palette.keyBorder, topLeft = tl, size = sz, cornerRadius = cr, style = stroke)
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = "⌫",
            fontFamily = legendFont,
            fontWeight = FontWeight.Bold,
            fontSize = 18.sp,
            color = palette.textSecondary,
        )
    }
}

@Composable
private fun SpacebarKey(
    label: String,
    palette: KbdPalette,
    height: Dp,
    modifier: Modifier,
    onDownFeedback: () -> Unit,
    onTap: () -> Unit,
    onScrubDelta: ((Float) -> Unit)?,
    onScrubEnd: (() -> Unit)?,
    onSwipeUp: (() -> Unit)?,
) {
    val scope = rememberCoroutineScope()
    val legendFont = LocalLegendFont.current
    val pressAnim = remember { Animatable(0f) }
    var scrubbing by remember { mutableStateOf(false) }
    val halfHGap = (palette.horizontalKeyGapDp * 0.5f).dp
    val halfVGap = (palette.verticalRowGapDp * 0.5f).dp
    val cornerDp = palette.keyCornerRadiusDp

    Box(
        modifier = modifier
            .height(height + palette.verticalRowGapDp.dp)
            .pointerInput(onTap, onScrubDelta, onScrubEnd, onSwipeUp) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val startX = down.position.x
                    val startY = down.position.y
                    var lastX = startX
                    var isScrub = false
                    var swipedUp = false
                    onDownFeedback()
                    scope.launch { pressAnim.animateTo(1f, animationSpec = tween(durationMillis = 45)) }

                    while (true) {
                        val ev = awaitPointerEvent()
                        val change = ev.changes.firstOrNull { it.id == down.id }
                        if (change == null || !change.pressed) {
                            scrubbing = false
                            scope.launch { pressAnim.animateTo(0f, animationSpec = tween(durationMillis = 60)) }
                            when {
                                swipedUp -> Unit
                                isScrub -> onScrubEnd?.invoke()
                                else -> onTap()
                            }
                            break
                        }
                        val dyFromStart = change.position.y - startY
                        val dxFromStart = change.position.x - startX
                        if (!isScrub && !swipedUp && onSwipeUp != null && dyFromStart < -36f && abs(dyFromStart) > abs(dxFromStart)) {
                            swipedUp = true
                            onSwipeUp()
                            change.consume()
                        } else if (onScrubDelta != null && !swipedUp) {
                            if (!isScrub && abs(dxFromStart) > 20f) {
                                isScrub = true
                                scrubbing = true
                                lastX = change.position.x
                            }
                            if (isScrub) {
                                val dx = change.position.x - lastX
                                lastX = change.position.x
                                onScrubDelta(dx)
                                change.consume()
                            }
                        }
                    }
                }
            }
            .padding(horizontal = halfHGap, vertical = halfVGap)
            .graphicsLayer {
                val s = 1f - 0.04f * pressAnim.value
                scaleX = s
                scaleY = s
            }
            .drawWithCache {
                val cr = CornerRadius(cornerDp * density, cornerDp * density)
                val strokeW = palette.keyBorderWidthDp.coerceAtLeast(0.75f) * density
                val stroke = Stroke(width = strokeW)
                val tl = Offset(strokeW * 0.5f, strokeW * 0.5f)
                val sz = Size((size.width - strokeW).coerceAtLeast(1f), (size.height - strokeW).coerceAtLeast(1f))
                onDrawBehind {
                    val active = pressAnim.value > 0.3f
                    drawRoundRect(color = if (active) palette.keyPressedBg else palette.keyBg, cornerRadius = cr)
                    drawRoundRect(color = if (scrubbing || active) palette.ledAccent else palette.keyBorder, topLeft = tl, size = sz, cornerRadius = cr, style = stroke)
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = if (scrubbing) "◂  CURSOR  ▸" else label,
            fontFamily = legendFont,
            fontWeight = if (scrubbing) FontWeight.Bold else FontWeight.Medium,
            fontSize = 10.sp,
            letterSpacing = if (scrubbing) 1.4.sp else 2.sp,
            color = if (scrubbing) palette.ledAccent else palette.textMuted,
        )
    }
}
