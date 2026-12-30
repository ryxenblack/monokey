package dev.kbd01.ime.ui.keyboard

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.kbd01.ime.data.prefs.KeycapStyle
import dev.kbd01.ime.ui.theme.KbdPalette
import dev.kbd01.ime.ui.theme.LocalLegendFont
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Immutable
data class KeyPreviewAnchor(
    val label: String,
    val centerX: Float,
    val rowTopY: Float,
)

/**
 * Zero-allocation 120fps KeyCap:
 * - Uses drawWithCache so CornerRadius/Stroke objects are cached across frames.
 * - Zero onGloballyPositioned calls — popup coordinates are precomputed deterministically!
 * - Fires depression, sound, haptics, and preview IMMEDIATELY on touch-down (awaitFirstDown).
 * - Animates press scale (0.93f) and pulsing LED strictly inside graphicsLayer / draw phase.
 */
@Composable
fun KeyCap(
    label: String,
    palette: KbdPalette,
    modifier: Modifier = Modifier,
    height: Dp = palette.keyHeightDp.dp,
    subLabel: String? = null,
    showHint: Boolean = true,
    isFunctionKey: Boolean = false,
    isActive: Boolean = false,
    showLed: Boolean = false,
    pulseLed: Boolean = false,
    longPressDelayMs: Int = 320,
    fontSize: TextUnit = if (isFunctionKey) (11f * palette.keyLegendScale).sp else (18f * palette.keyLegendScale).sp,
    onDownFeedback: (() -> Unit)? = null,
    onPreviewShow: (() -> Unit)? = null,
    onPreviewHide: (() -> Unit)? = null,
    onPress: () -> Unit,
    onLongPress: (() -> Unit)? = null,
) {
    val scope = rememberCoroutineScope()
    val pressAnim = remember { Animatable(0f) }
    val legendFont = LocalLegendFont.current

    val ledAlphaState: State<Float> = if (showLed && pulseLed) {
        rememberInfiniteTransition(label = "ledPulse").animateFloat(
            initialValue = 0.40f,
            targetValue = 1.0f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 820, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "ledAlpha",
        )
    } else {
        remember { mutableFloatStateOf(1f) }
    }

    val halfHGap = (palette.horizontalKeyGapDp * 0.5f).dp
    val halfVGap = (palette.verticalRowGapDp * 0.5f).dp
    val cornerDp = palette.keyCornerRadiusDp
    val borderDp = palette.keyBorderWidthDp

    val baseBg = when {
        isActive && palette.isGlass -> palette.ledAccent.copy(alpha = 0.28f)
        isActive -> if (palette.isLight) palette.textPrimary else palette.keyPressedBg
        palette.keycapStyle == KeycapStyle.BORDERLESS -> Color.Transparent
        palette.keycapStyle == KeycapStyle.OUTLINE -> Color.Transparent
        isFunctionKey -> palette.keyFuncBg
        else -> palette.keyBg
    }
    val legendColor = when {
        isActive && palette.isLight && !palette.isGlass -> Color.White
        isActive && palette.isAmberGlow -> palette.ledAccent
        isFunctionKey -> palette.textSecondary
        else -> palette.textPrimary
    }
    val pressedLegendColor = if (palette.isLight) Color.Black else Color.White

    Box(
        modifier = modifier
            .height(height + palette.verticalRowGapDp.dp)
            .pointerInput(onPress, onLongPress, onDownFeedback, onPreviewShow, longPressDelayMs, label) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    down.consume()

                    onDownFeedback?.invoke()
                    if (!isFunctionKey) onPreviewShow?.invoke()

                    val animJob = scope.launch {
                        pressAnim.animateTo(
                            targetValue = 1f,
                            animationSpec = spring(dampingRatio = 0.65f, stiffness = Spring.StiffnessHigh),
                        )
                    }

                    var longFired = false
                    val lpJob: Job? = if (onLongPress != null) {
                        scope.launch {
                            delay(longPressDelayMs.toLong())
                            longFired = true
                            onPreviewHide?.invoke()
                            onLongPress()
                        }
                    } else {
                        null
                    }

                    val up = waitForUpOrCancellation()
                    lpJob?.cancel()
                    animJob.cancel()
                    onPreviewHide?.invoke()
                    scope.launch {
                        pressAnim.animateTo(
                            targetValue = 0f,
                            animationSpec = spring(dampingRatio = 0.65f, stiffness = Spring.StiffnessHigh),
                        )
                    }

                    if (up != null && !longFired) {
                        onPress()
                    }
                }
            }
            .padding(horizontal = halfHGap, vertical = halfVGap)
            .graphicsLayer {
                val scale = 1f - 0.07f * pressAnim.value
                scaleX = scale
                scaleY = scale
            }
            .drawWithCache {
                val rad = cornerDp * density
                val cr = CornerRadius(rad, rad)
                val strokeW = when (palette.keycapStyle) {
                    KeycapStyle.SCULPTED -> borderDp * density
                    KeycapStyle.OUTLINE -> borderDp.coerceAtLeast(0.75f) * density
                    KeycapStyle.BORDERLESS -> if (isActive) 0.75f * density else 0f
                }
                val strokeStyle = Stroke(width = strokeW.coerceAtLeast(0.75f * density))
                val halfStroke = strokeW * 0.5f
                val borderSize = Size(
                    (size.width - strokeW).coerceAtLeast(1f),
                    (size.height - strokeW).coerceAtLeast(1f),
                )
                val topLeftBorder = Offset(halfStroke, halfStroke)
                val activeAccent = palette.ledAccent.copy(alpha = if (palette.isGlass) 0.75f else 0.90f)
                val ledRadius = 2.5f * density
                val ledCenter = Offset(7f * density, 6.5f * density)
                val edgePad = rad.coerceAtLeast(4f)

                onDrawBehind {
                    val p = pressAnim.value
                    val fill = if (p > 0.02f) lerpColor(baseBg, palette.keyPressedBg, p) else baseBg
                    if (fill.alpha > 0.005f) {
                        drawRoundRect(color = fill, cornerRadius = cr)
                    }

                    // Top inner specular highlight (alpha 0.08f) + bottom lip on sculpted keys
                    if (palette.keycapStyle == KeycapStyle.SCULPTED && p < 0.7f) {
                        val fade = 1f - p
                        drawLine(
                            color = palette.keyInnerHighlight.copy(alpha = palette.keyInnerHighlight.alpha * fade),
                            start = Offset(edgePad, 1f),
                            end = Offset(size.width - edgePad, 1f),
                            strokeWidth = 1.0f * density,
                        )
                        if (!palette.isGlass) {
                            drawLine(
                                color = palette.keyShadowLip.copy(alpha = fade),
                                start = Offset(edgePad, size.height - 1f),
                                end = Offset(size.width - edgePad, size.height - 1f),
                                strokeWidth = 1.4f * density,
                            )
                        }
                    }

                    if (strokeW > 0.1f || (palette.keycapStyle == KeycapStyle.BORDERLESS && p > 0.05f)) {
                        val bc = when {
                            isActive -> activeAccent
                            p > 0.02f -> lerpColor(palette.keyBorder, activeAccent, p)
                            else -> palette.keyBorder
                        }
                        drawRoundRect(
                            color = bc,
                            topLeft = topLeftBorder,
                            size = borderSize,
                            cornerRadius = cr,
                            style = strokeStyle,
                        )
                    }

                    if (showLed) {
                        drawCircle(
                            color = palette.ledAccent.copy(alpha = ledAlphaState.value),
                            radius = ledRadius,
                            center = ledCenter,
                        )
                    }
                }
            },
    ) {
        if (showHint && !subLabel.isNullOrEmpty()) {
            Text(
                text = subLabel,
                fontFamily = legendFont,
                fontWeight = FontWeight.Medium,
                fontSize = (8f * palette.keyLegendScale).sp,
                color = palette.textPrimary.copy(alpha = 0.42f),
                maxLines = 1,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 2.dp, end = 4.dp),
            )
        }

        Text(
            text = label,
            fontFamily = legendFont,
            fontWeight = if (isFunctionKey) FontWeight.SemiBold else FontWeight.Bold,
            fontSize = fontSize,
            color = if (isFunctionKey || isActive || palette.isAmberGlow || palette.isLight) legendColor else pressedLegendColor,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Clip,
            modifier = Modifier
                .align(Alignment.Center)
                .graphicsLayer {
                    // Draw-phase brightness lift to pure #FFFFFF on touch-down (zero recompositions)
                    alpha = if (isFunctionKey || isActive) 1f else 0.84f + 0.16f * pressAnim.value
                },
        )
    }
}

private fun lerpColor(a: Color, b: Color, t: Float): Color {
    val c = t.coerceIn(0f, 1f)
    return Color(
        red = a.red + (b.red - a.red) * c,
        green = a.green + (b.green - a.green) * c,
        blue = a.blue + (b.blue - a.blue) * c,
        alpha = a.alpha + (b.alpha - a.alpha) * c,
    )
}
