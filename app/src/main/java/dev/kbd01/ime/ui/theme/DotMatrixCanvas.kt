package dev.kbd01.ime.ui.theme

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import kotlin.math.cos
import kotlin.math.sin

/**
 * Draw-phase-deferred dot-matrix backdrop + restrained radial ambient blur mesh.
 * Reads animated phase strictly inside onDrawBehind -> ZERO recompositions per 120Hz frame!
 */
@Composable
fun DotMatrixBackground(
    palette: KbdPalette,
    modifier: Modifier = Modifier,
    animateMesh: Boolean = true,
    content: @Composable BoxScope.() -> Unit,
) {
    val phaseState: State<Float> = if (palette.isGlass && animateMesh) {
        val transition = rememberInfiniteTransition(label = "monokeyGlassMesh")
        transition.animateFloat(
            initialValue = 0f,
            targetValue = (Math.PI * 2).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 14000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "meshPhase",
        )
    } else {
        remember { mutableFloatStateOf(0f) }
    }

    Box(
        modifier = modifier.drawWithCache {
            val w = size.width
            val h = size.height
            val stepPx = if (palette.dotSpacingDp > 2f && palette.dotAlpha > 0.005f) {
                palette.dotSpacingDp * density
            } else {
                0f
            }
            val dotRadius = (if (palette.dotSpacingDp in 1f..10.5f) 0.9f else 0.8f) * density
            val dotPaintColor = palette.dotColor.copy(alpha = palette.dotAlpha.coerceIn(0f, 1f))
            val staticGlowBrush = if (!palette.isGlass && palette.blurIntensity > 0.01f) {
                Brush.radialGradient(
                    colors = listOf(
                        palette.blurAccent.copy(alpha = (if (palette.isAmberGlow) 0.18f else 0.14f) * palette.blurIntensity),
                        Color.Transparent,
                    ),
                    center = Offset(w * 0.5f, h * 0.08f),
                    radius = maxOf(w, h) * 0.62f,
                )
            } else {
                null
            }

            // Precompute dot offsets once per resize/settings change so 120Hz draws zero math
            val dotOffsets = if (stepPx > 2f) {
                val list = ArrayList<Offset>(((w / stepPx) * (h / stepPx)).toInt().coerceAtLeast(16))
                var y = stepPx * 0.5f
                while (y < h) {
                    var x = stepPx * 0.5f
                    while (x < w) {
                        list.add(Offset(x, y))
                        x += stepPx
                    }
                    y += stepPx
                }
                list
            } else {
                emptyList()
            }

            onDrawBehind {
                drawRect(color = palette.background)

                val blur = palette.blurIntensity
                if (palette.isGlass && blur > 0.01f) {
                    val phase = phaseState.value
                    val ox1 = w * (0.28f + 0.14f * cos(phase))
                    val oy1 = h * (0.25f + 0.16f * sin(phase))
                    val ox2 = w * (0.76f + 0.12f * sin(phase + 1.8f))
                    val oy2 = h * (0.72f + 0.14f * cos(phase + 1.1f))
                    val r1 = maxOf(w, h) * 0.72f
                    val r2 = maxOf(w, h) * 0.65f
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(palette.blurAccent.copy(alpha = 0.42f * blur), Color.Transparent),
                            center = Offset(ox1, oy1),
                            radius = r1,
                        ),
                        radius = r1,
                        center = Offset(ox1, oy1),
                    )
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(Color(0xFF3E68FF).copy(alpha = 0.24f * blur), Color.Transparent),
                            center = Offset(ox2, oy2),
                            radius = r2,
                        ),
                        radius = r2,
                        center = Offset(ox2, oy2),
                    )
                } else if (staticGlowBrush != null) {
                    drawRect(brush = staticGlowBrush)
                }

                for (i in dotOffsets.indices) {
                    drawCircle(color = dotPaintColor, radius = dotRadius, center = dotOffsets[i])
                }
            }
        },
        content = content,
    )
}
