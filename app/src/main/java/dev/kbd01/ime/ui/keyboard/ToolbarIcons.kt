package dev.kbd01.ime.ui.keyboard

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.kbd01.ime.data.prefs.ToolbarSlot

/**
 * Custom crisp 1.5dp-stroke geometric vector icons drawn via drawWithCache (zero allocation,
 * zero external material-icons-extended bloat).
 */
@Composable
fun ToolbarVectorIcon(
    slot: ToolbarSlot,
    tint: Color,
    size: Dp = 14.dp,
) {
    Box(
        modifier = Modifier
            .size(size)
            .drawWithCache {
                val w = this.size.width
                val h = this.size.height
                val stroke = Stroke(width = 1.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                val p = Path()

                when (slot) {
                    ToolbarSlot.UNDO -> {
                        p.moveTo(w * 0.35f, h * 0.22f)
                        p.lineTo(w * 0.14f, h * 0.43f)
                        p.lineTo(w * 0.35f, h * 0.64f)
                        p.moveTo(w * 0.16f, h * 0.43f)
                        p.lineTo(w * 0.64f, h * 0.43f)
                        p.quadraticTo(w * 0.86f, h * 0.43f, w * 0.86f, h * 0.66f)
                        p.quadraticTo(w * 0.86f, h * 0.82f, w * 0.62f, h * 0.82f)
                    }
                    ToolbarSlot.REDO -> {
                        p.moveTo(w * 0.65f, h * 0.22f)
                        p.lineTo(w * 0.86f, h * 0.43f)
                        p.lineTo(w * 0.65f, h * 0.64f)
                        p.moveTo(w * 0.84f, h * 0.43f)
                        p.lineTo(w * 0.36f, h * 0.43f)
                        p.quadraticTo(w * 0.14f, h * 0.43f, w * 0.14f, h * 0.66f)
                        p.quadraticTo(w * 0.14f, h * 0.82f, w * 0.38f, h * 0.82f)
                    }
                    ToolbarSlot.TRACKPAD -> {
                        // Crosshair arrows
                        p.moveTo(w * 0.50f, h * 0.14f); p.lineTo(w * 0.50f, h * 0.86f)
                        p.moveTo(w * 0.14f, h * 0.50f); p.lineTo(w * 0.86f, h * 0.50f)
                        p.moveTo(w * 0.38f, h * 0.26f); p.lineTo(w * 0.50f, h * 0.14f); p.lineTo(w * 0.62f, h * 0.26f)
                        p.moveTo(w * 0.38f, h * 0.74f); p.lineTo(w * 0.50f, h * 0.86f); p.lineTo(w * 0.62f, h * 0.74f)
                    }
                    ToolbarSlot.CLIPBOARD -> {
                        p.moveTo(w * 0.34f, h * 0.20f); p.lineTo(w * 0.66f, h * 0.20f)
                        p.moveTo(w * 0.26f, h * 0.48f); p.lineTo(w * 0.74f, h * 0.48f)
                        p.moveTo(w * 0.26f, h * 0.68f); p.lineTo(w * 0.58f, h * 0.68f)
                    }
                    ToolbarSlot.SNIPPETS -> {
                        // Semicolon/lightning bracket
                        p.moveTo(w * 0.34f, h * 0.24f); p.lineTo(w * 0.16f, h * 0.50f); p.lineTo(w * 0.34f, h * 0.76f)
                        p.moveTo(w * 0.66f, h * 0.24f); p.lineTo(w * 0.84f, h * 0.50f); p.lineTo(w * 0.66f, h * 0.76f)
                        p.moveTo(w * 0.56f, h * 0.26f); p.lineTo(w * 0.44f, h * 0.74f)
                    }
                    ToolbarSlot.SCRATCHPAD -> {
                        p.moveTo(w * 0.22f, h * 0.74f); p.lineTo(w * 0.70f, h * 0.26f); p.lineTo(w * 0.80f, h * 0.36f); p.lineTo(w * 0.32f, h * 0.84f); p.close()
                    }
                    ToolbarSlot.ONE_HANDED -> {
                        p.moveTo(w * 0.44f, h * 0.28f); p.lineTo(w * 0.20f, h * 0.50f); p.lineTo(w * 0.44f, h * 0.72f)
                    }
                    ToolbarSlot.INCOGNITO -> {
                        // Eye-slash / dot visor
                        p.moveTo(w * 0.14f, h * 0.52f)
                        p.quadraticTo(w * 0.50f, h * 0.18f, w * 0.86f, h * 0.52f)
                        p.quadraticTo(w * 0.50f, h * 0.84f, w * 0.14f, h * 0.52f)
                        p.moveTo(w * 0.20f, h * 0.80f); p.lineTo(w * 0.80f, h * 0.20f)
                    }
                    ToolbarSlot.THEME_SWITCH -> {
                        // Half-filled circle contrast glyph
                        p.moveTo(w * 0.50f, h * 0.16f); p.lineTo(w * 0.50f, h * 0.84f)
                    }
                    ToolbarSlot.MACROS -> {
                        p.moveTo(w * 0.58f, h * 0.14f); p.lineTo(w * 0.28f, h * 0.54f); p.lineTo(w * 0.52f, h * 0.54f)
                        p.lineTo(w * 0.42f, h * 0.86f); p.lineTo(w * 0.74f, h * 0.46f); p.lineTo(w * 0.50f, h * 0.46f); p.close()
                    }
                    ToolbarSlot.CTRL -> {
                        // Crisp hardware caret (^) representing CTRL modifier chord
                        p.moveTo(w * 0.18f, h * 0.66f); p.lineTo(w * 0.50f, h * 0.26f); p.lineTo(w * 0.82f, h * 0.66f)
                    }
                }

                onDrawBehind {
                    when (slot) {
                        ToolbarSlot.CLIPBOARD -> {
                            drawRoundRect(
                                color = tint,
                                topLeft = Offset(w * 0.18f, h * 0.20f),
                                size = Size(w * 0.64f, h * 0.68f),
                                cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx()),
                                style = stroke,
                            )
                        }
                        ToolbarSlot.ONE_HANDED -> {
                            drawRoundRect(
                                color = tint,
                                topLeft = Offset(w * 0.50f, h * 0.16f),
                                size = Size(w * 0.34f, h * 0.68f),
                                cornerRadius = CornerRadius(1.5.dp.toPx(), 1.5.dp.toPx()),
                                style = stroke,
                            )
                        }
                        ToolbarSlot.THEME_SWITCH -> {
                            drawCircle(color = tint, radius = w * 0.34f, center = Offset(w * 0.50f, h * 0.50f), style = stroke)
                        }
                        else -> Unit
                    }
                    drawPath(path = p, color = tint, style = stroke)
                }
            },
    )
}
