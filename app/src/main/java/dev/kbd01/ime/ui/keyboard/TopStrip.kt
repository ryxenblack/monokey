package dev.kbd01.ime.ui.keyboard

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.kbd01.ime.data.prefs.ToolbarSlot
import dev.kbd01.ime.data.prefs.ToolbarStyle
import dev.kbd01.ime.ui.theme.KbdPalette
import dev.kbd01.ime.ui.theme.LocalLegendFont

/**
 * Locked 38dp toolbar with custom 1.5dp geometric vector icons, optional 7.5sp dot-matrix
 * micro-labels, pulsing INCOGNITO LED, and instant long-press tooltip callback.
 */
@Composable
fun TopStrip(
    slots: List<ToolbarSlot>,
    toolbarStyle: ToolbarStyle,
    palette: KbdPalette,
    activePanel: ActivePanel,
    canUndo: Boolean,
    canRedo: Boolean,
    incognito: Boolean,
    ctrlLatched: Boolean = false,
    onSlotClick: (ToolbarSlot) -> Unit,
    onSlotTooltip: (String?) -> Unit,
    onOpenSettings: () -> Unit,
) {
    val legendFont = LocalLegendFont.current
    val pulseState: State<Float> = if (incognito) {
        rememberInfiniteTransition(label = "incognitoLed").animateFloat(
            initialValue = 0.4f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(900, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "incAlpha",
        )
    } else {
        remember { mutableFloatStateOf(0f) }
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(KeyboardLayoutMath.TOOLBAR_HEIGHT_DP.dp)
            .background(palette.surface)
            .drawWithCache {
                val border = palette.keyBorder
                val led = palette.ledAccent
                val r = 2.8.dp.toPx()
                val cy = size.height * 0.5f
                val cx = 7.dp.toPx()
                onDrawBehind {
                    drawLine(border, Offset(0f, size.height - 0.5f), Offset(size.width, size.height - 0.5f), 0.75.dp.toPx())
                    if (incognito) {
                        drawCircle(color = led.copy(alpha = pulseState.value), radius = r, center = Offset(cx, cy))
                    }
                }
            }
            .padding(start = if (incognito) 15.dp else 6.dp, end = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        slots.take(5).forEach { slot ->
            val active = when (slot) {
                ToolbarSlot.TRACKPAD -> activePanel == ActivePanel.CURSOR
                ToolbarSlot.CLIPBOARD -> activePanel == ActivePanel.CLIPBOARD
                ToolbarSlot.SNIPPETS -> activePanel == ActivePanel.SNIPPETS
                ToolbarSlot.SCRATCHPAD -> activePanel == ActivePanel.SCRATCHPAD
                ToolbarSlot.MACROS -> activePanel == ActivePanel.MACROS
                ToolbarSlot.INCOGNITO -> incognito
                ToolbarSlot.CTRL -> ctrlLatched
                else -> false
            }
            val enabled = when (slot) {
                ToolbarSlot.UNDO -> canUndo
                ToolbarSlot.REDO -> canRedo
                else -> true
            }
            val tint = when {
                active -> palette.ledAccent
                enabled -> palette.textPrimary
                else -> palette.textMuted.copy(alpha = 0.42f)
            }
            val shape = RoundedCornerShape(6.dp)
            Column(
                modifier = Modifier
                    .weight(1f)
                    .height(31.dp)
                    .clip(shape)
                    .background(if (active) palette.ledAccent.copy(alpha = 0.14f) else palette.surfaceAlt)
                    .border(
                        width = 0.75.dp,
                        color = when {
                            active -> palette.ledAccent
                            enabled -> palette.keyBorder
                            else -> palette.keyBorder.copy(alpha = 0.35f)
                        },
                        shape = shape,
                    )
                    .pointerInput(slot, enabled, onSlotClick, onSlotTooltip) {
                        detectTapGestures(
                            onTap = { if (enabled) onSlotClick(slot) },
                            onLongPress = { onSlotTooltip(slot.tooltip) },
                            onPress = {
                                tryAwaitRelease()
                                onSlotTooltip(null)
                            },
                        )
                    },
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(1.dp, Alignment.CenterVertically),
            ) {
                ToolbarVectorIcon(
                    slot = slot,
                    tint = tint,
                    size = if (toolbarStyle == ToolbarStyle.ICON_ONLY) 15.dp else 12.dp,
                )
                if (toolbarStyle == ToolbarStyle.ICON_AND_LABEL) {
                    Text(
                        text = slot.shortLabel,
                        fontFamily = legendFont,
                        fontWeight = FontWeight.Bold,
                        fontSize = 7.5.sp,
                        lineHeight = 8.sp,
                        letterSpacing = 0.4.sp,
                        color = tint,
                        maxLines = 1,
                    )
                }
            }
        }

        ActionMiniChip("CFG", enabled = true, palette = palette, onClick = onOpenSettings)
    }
}

@Composable
fun ActionMiniChip(
    label: String,
    enabled: Boolean,
    palette: KbdPalette,
    onClick: () -> Unit,
) {
    val legendFont = LocalLegendFont.current
    val shape = RoundedCornerShape(6.dp)
    Box(
        modifier = Modifier
            .height(26.dp)
            .clip(shape)
            .background(palette.surfaceAlt)
            .border(0.75.dp, if (enabled) palette.keyBorder else palette.keyBorder.copy(alpha = 0.4f), shape)
            .pointerInput(enabled, onClick) {
                if (enabled) detectTapGestures { onClick() }
            }
            .padding(horizontal = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            fontFamily = legendFont,
            fontWeight = FontWeight.Bold,
            fontSize = 9.sp,
            color = if (enabled) palette.textPrimary else palette.textMuted.copy(alpha = 0.45f),
        )
    }
}

/**
 * Uniform header bar displayed inside CURSOR, CLIPBOARD, SNIPPETS, SCRATCHPAD, and MACROS
 * with a clear [ ← KEYS ] exit pill on the left and active mode LED indicator.
 */
@Composable
fun PanelModeHeader(
    title: String,
    palette: KbdPalette,
    onBackToKeys: () -> Unit,
    trailing: (@Composable () -> Unit)? = null,
) {
    val legendFont = LocalLegendFont.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(32.dp)
            .padding(horizontal = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        val pillShape = RoundedCornerShape(6.dp)
        Box(
            modifier = Modifier
                .height(25.dp)
                .clip(pillShape)
                .background(palette.surfaceAlt)
                .border(0.75.dp, palette.keyBorder, pillShape)
                .pointerInput(onBackToKeys) { detectTapGestures { onBackToKeys() } }
                .padding(horizontal = 9.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = "← KEYS",
                fontFamily = legendFont,
                fontWeight = FontWeight.Bold,
                fontSize = 9.sp,
                letterSpacing = 0.6.sp,
                color = palette.textPrimary,
            )
        }
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(5.dp)
                    .drawWithCache {
                        val c = palette.ledAccent
                        onDrawBehind { drawCircle(color = c) }
                    },
            )
            Text(
                text = title,
                fontFamily = legendFont,
                fontWeight = FontWeight.Bold,
                fontSize = 10.sp,
                letterSpacing = 1.sp,
                color = palette.textSecondary,
                maxLines = 1,
            )
        }
        if (trailing != null) trailing()
    }
}
