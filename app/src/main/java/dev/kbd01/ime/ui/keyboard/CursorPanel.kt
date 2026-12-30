package dev.kbd01.ime.ui.keyboard

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.kbd01.ime.ui.theme.DotoFontFamily
import dev.kbd01.ime.ui.theme.KbdPalette
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

enum class CursorControlMode {
    TRACKPAD,
    ARROWS,
}

@Composable
fun CursorPanel(
    palette: KbdPalette,
    height: Dp,
    mode: CursorControlMode,
    selectMode: Boolean,
    sensitivity: Float = 1.0f,
    onModeChange: (CursorControlMode) -> Unit,
    onToggleSelect: () -> Unit,
    onMoveLeft: () -> Unit,
    onMoveRight: () -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onCopy: () -> Unit,
    onCut: () -> Unit,
    onPaste: () -> Unit,
    onSelectAll: () -> Unit,
    onBackToKeys: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .height(height)
            .padding(horizontal = 6.dp, vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        PanelModeHeader(
            title = if (selectMode) "CURSOR · SELECT" else "CURSOR · TRACKPAD",
            palette = palette,
            onBackToKeys = onBackToKeys,
        )
        // Mode & clipboard action utility strip
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            PanelPill("PAD", mode == CursorControlMode.TRACKPAD, palette, Modifier.weight(1f)) {
                onModeChange(CursorControlMode.TRACKPAD)
            }
            PanelPill("DPAD", mode == CursorControlMode.ARROWS, palette, Modifier.weight(1f)) {
                onModeChange(CursorControlMode.ARROWS)
            }
            PanelPill("SEL", selectMode, palette, Modifier.weight(1f), onClick = onToggleSelect)
            PanelPill("CPY", false, palette, Modifier.weight(0.9f), onClick = onCopy)
            PanelPill("CUT", false, palette, Modifier.weight(0.9f), onClick = onCut)
            PanelPill("PST", false, palette, Modifier.weight(0.9f), onClick = onPaste)
            PanelPill("ALL", false, palette, Modifier.weight(0.9f), onClick = onSelectAll)
        }

        if (mode == CursorControlMode.TRACKPAD) {
            TrackpadSurface(
                palette = palette,
                selectMode = selectMode,
                sensitivity = sensitivity,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                onMoveLeft = onMoveLeft,
                onMoveRight = onMoveRight,
                onMoveUp = onMoveUp,
                onMoveDown = onMoveDown,
            )
        } else {
            ArrowDpadGrid(
                palette = palette,
                selectMode = selectMode,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                onMoveLeft = onMoveLeft,
                onMoveRight = onMoveRight,
                onMoveUp = onMoveUp,
                onMoveDown = onMoveDown,
                onBackToKeys = onBackToKeys,
            )
        }
    }
}

@Composable
private fun TrackpadSurface(
    palette: KbdPalette,
    selectMode: Boolean,
    sensitivity: Float = 1.0f,
    modifier: Modifier,
    onMoveLeft: () -> Unit,
    onMoveRight: () -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
) {
    val shape = RoundedCornerShape(10.dp)
    var touchPoint by remember { mutableStateOf<Offset?>(null) }

    val latestLeft by rememberUpdatedState(onMoveLeft)
    val latestRight by rememberUpdatedState(onMoveRight)
    val latestUp by rememberUpdatedState(onMoveUp)
    val latestDown by rememberUpdatedState(onMoveDown)
    val latestSens by rememberUpdatedState(sensitivity)

    Box(
        modifier = modifier
            // Safe inner margin + systemGestureExclusion prevents Android edge/back conflicts
            .padding(horizontal = 4.dp, vertical = 2.dp)
            .systemGestureExclusion()
            .clip(shape)
            .background(palette.surfaceAlt.copy(alpha = if (palette.isGlass) 0.45f else 1f))
            .border(
                width = 0.75.dp,
                color = if (selectMode || touchPoint != null) palette.ledAccent else palette.keyBorder,
                shape = shape,
            )
            // Use stable Unit key so drag never restarts mid-gesture; consume EVERY event (down + moves)
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    down.consume()
                    val safeSens = latestSens.coerceIn(0.5f, 2.0f)
                    val stepX = (16.dp.toPx() / safeSens).coerceAtLeast(8f)
                    val stepY = (24.dp.toPx() / safeSens).coerceAtLeast(12f)
                    var lastPos = down.position
                    var accumX = 0f
                    var accumY = 0f
                    touchPoint = down.position

                    while (true) {
                        val ev = awaitPointerEvent()
                        // Consume ALL pointer changes so vertical drags never bubble to any parent/IME dismiss handler
                        ev.changes.forEach { it.consume() }
                        val change = ev.changes.firstOrNull { it.id == down.id }
                        if (change == null || !change.pressed) {
                            touchPoint = null
                            break
                        }
                        touchPoint = change.position
                        val dx = change.position.x - lastPos.x
                        val dy = change.position.y - lastPos.y
                        lastPos = change.position
                        accumX += dx
                        accumY += dy

                        while (accumX >= stepX) {
                            accumX -= stepX
                            latestRight()
                        }
                        while (accumX <= -stepX) {
                            accumX += stepX
                            latestLeft()
                        }
                        while (accumY >= stepY) {
                            accumY -= stepY
                            latestDown()
                        }
                        while (accumY <= -stepY) {
                            accumY += stepY
                            latestUp()
                        }
                    }
                }
            },
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val step = 16.dp.toPx()
            val dotColor = palette.dotColor.copy(alpha = 0.22f)
            var y = step * 0.5f
            while (y < size.height) {
                var x = step * 0.5f
                while (x < size.width) {
                    drawCircle(color = dotColor, radius = 1.4.dp.toPx(), center = Offset(x, y))
                    x += step
                }
                y += step
            }
            touchPoint?.let { pt ->
                drawLine(
                    color = palette.ledAccent.copy(alpha = 0.55f),
                    start = Offset(0f, pt.y),
                    end = Offset(size.width, pt.y),
                    strokeWidth = 1.dp.toPx(),
                )
                drawLine(
                    color = palette.ledAccent.copy(alpha = 0.55f),
                    start = Offset(pt.x, 0f),
                    end = Offset(pt.x, size.height),
                    strokeWidth = 1.dp.toPx(),
                )
                drawCircle(color = palette.ledAccent, radius = 5.dp.toPx(), center = pt)
            }
        }
        Text(
            text = if (selectMode) "DRAG TO SELECT" else "2D TRACKPAD",
            fontFamily = DotoFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 11.sp,
            letterSpacing = 2.sp,
            color = if (selectMode) palette.ledAccent else palette.textMuted,
            modifier = Modifier.align(Alignment.Center),
        )
    }
}

@Composable
private fun ArrowDpadGrid(
    palette: KbdPalette,
    selectMode: Boolean,
    modifier: Modifier,
    onMoveLeft: () -> Unit,
    onMoveRight: () -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onBackToKeys: () -> Unit,
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().weight(1f),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Box(modifier = Modifier.weight(1f))
            RepeatArrowKey("▲", palette, selectMode, Modifier.weight(1.2f), onMoveUp)
            Box(modifier = Modifier.weight(1f))
        }
        Row(
            modifier = Modifier.fillMaxWidth().weight(1f),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            RepeatArrowKey("◄", palette, selectMode, Modifier.weight(1f), onMoveLeft)
            KeyCap(
                label = "KEYS",
                palette = palette,
                isFunctionKey = true,
                fontSize = 12.sp,
                modifier = Modifier.weight(1.2f).height(52.dp),
                onPress = onBackToKeys,
            )
            RepeatArrowKey("►", palette, selectMode, Modifier.weight(1f), onMoveRight)
        }
        Row(
            modifier = Modifier.fillMaxWidth().weight(1f),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Box(modifier = Modifier.weight(1f))
            RepeatArrowKey("▼", palette, selectMode, Modifier.weight(1.2f), onMoveDown)
            Box(modifier = Modifier.weight(1f))
        }
    }
}

@Composable
private fun RepeatArrowKey(
    label: String,
    palette: KbdPalette,
    isSelect: Boolean,
    modifier: Modifier,
    onStep: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    var pressed by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(8.dp)

    Box(
        modifier = modifier
            .height(52.dp)
            .clip(shape)
            .background(if (pressed) palette.keyPressedBg else palette.keyBg)
            .border(1.dp, if (pressed || isSelect) palette.ledAccent else palette.keyBorder, shape)
            .pointerInput(onStep) {
                awaitPointerEventScope {
                    while (true) {
                        val downEv = awaitPointerEvent()
                        val down = downEv.changes.firstOrNull { it.pressed } ?: continue
                        pressed = true
                        val job: Job = scope.launch {
                            onStep()
                            delay(320L)
                            while (true) {
                                onStep()
                                delay(75L)
                            }
                        }
                        while (true) {
                            val ev = awaitPointerEvent()
                            val c = ev.changes.firstOrNull { it.id == down.id }
                            if (c == null || !c.pressed) {
                                job.cancel()
                                pressed = false
                                break
                            }
                        }
                    }
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            fontFamily = DotoFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 18.sp,
            color = if (pressed || isSelect) palette.ledAccent else palette.textPrimary,
        )
    }
}

@Composable
private fun PanelPill(
    label: String,
    active: Boolean,
    palette: KbdPalette,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(6.dp)
    Box(
        modifier = modifier
            .height(30.dp)
            .clip(shape)
            .background(if (active) palette.ledAccent.copy(alpha = 0.18f) else palette.surfaceAlt)
            .border(1.dp, if (active) palette.ledAccent else palette.keyBorder, shape)
            .pointerInput(onClick) { detectTapGestures { onClick() } },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            fontFamily = DotoFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 10.sp,
            color = if (active) palette.ledAccent else palette.textSecondary,
        )
    }
}
