package dev.kbd01.ime.ui.companion

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.kbd01.ime.ui.theme.DotoFontFamily
import dev.kbd01.ime.ui.theme.KbdPalette
import kotlinx.coroutines.launch

@Composable
fun SectionLabel(
    text: String,
    palette: KbdPalette,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(
            modifier = Modifier
                .size(5.dp)
                .clip(CircleShape)
                .background(palette.ledAccent),
        )
        Text(
            text = text,
            fontFamily = DotoFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 11.sp,
            letterSpacing = 1.6.sp,
            color = palette.textSecondary,
        )
    }
}

@Composable
fun HardwareCard(
    palette: KbdPalette,
    modifier: Modifier = Modifier,
    highlightBorder: Boolean = false,
    content: @Composable () -> Unit,
) {
    val shape = RoundedCornerShape(10.dp)
    val borderColor by animateColorAsState(
        targetValue = if (highlightBorder) palette.ledAccent.copy(alpha = 0.78f) else palette.keyBorder,
        animationSpec = tween(durationMillis = 180),
        label = "cardBorder",
    )
    Box(
        modifier = modifier
            .fillMaxWidth()
            .animateContentSize(animationSpec = spring(stiffness = Spring.StiffnessMediumLow))
            .clip(shape)
            .background(palette.surface.copy(alpha = if (palette.isGlass) 0.58f else 0.94f))
            .border(width = 0.75.dp, color = borderColor, shape = shape)
            .padding(14.dp),
    ) {
        content()
    }
}

/**
 * Hardware-style pill toggle switch with spring-animated circular LED thumb & color interpolation.
 */
@Composable
fun HardwareToggleTile(
    label: String,
    enabled: Boolean,
    palette: KbdPalette,
    modifier: Modifier = Modifier,
    onToggle: () -> Unit,
) {
    val shape = RoundedCornerShape(9.dp)
    val trackShape = RoundedCornerShape(12.dp)
    val borderColor by animateColorAsState(
        targetValue = if (enabled) palette.ledAccent else palette.keyBorder,
        animationSpec = tween(160),
        label = "toggleBorder",
    )
    val bgColor by animateColorAsState(
        targetValue = if (enabled) palette.surfaceAlt else palette.surface,
        animationSpec = tween(160),
        label = "toggleBg",
    )
    val trackColor by animateColorAsState(
        targetValue = if (enabled) palette.ledAccent.copy(alpha = 0.24f) else palette.background,
        animationSpec = tween(160),
        label = "trackColor",
    )
    val thumbColor by animateColorAsState(
        targetValue = if (enabled) palette.ledAccent else palette.textMuted.copy(alpha = 0.55f),
        animationSpec = tween(160),
        label = "thumbColor",
    )
    val thumbOffset by animateDpAsState(
        targetValue = if (enabled) 16.dp else 0.dp,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMedium),
        label = "thumbSlide",
    )

    Column(
        modifier = modifier
            .clip(shape)
            .background(bgColor)
            .border(width = 0.75.dp, color = borderColor, shape = shape)
            .clickable { onToggle() }
            .padding(horizontal = 12.dp, vertical = 11.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Box(
                modifier = Modifier
                    .size(width = 34.dp, height = 18.dp)
                    .clip(trackShape)
                    .background(trackColor)
                    .border(0.75.dp, borderColor, trackShape)
                    .padding(horizontal = 3.dp),
                contentAlignment = Alignment.CenterStart,
            ) {
                Box(
                    modifier = Modifier
                        .offset(x = thumbOffset)
                        .size(12.dp)
                        .clip(CircleShape)
                        .background(thumbColor),
                )
            }
            Text(
                text = if (enabled) "ON" else "OFF",
                fontFamily = DotoFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 10.sp,
                color = if (enabled) palette.ledAccent else palette.textMuted,
            )
        }
        Text(
            text = label,
            fontFamily = DotoFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 10.5.sp,
            letterSpacing = 0.8.sp,
            color = if (enabled) palette.textPrimary else palette.textSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
fun SegmentedSelectorRow(
    options: List<String>,
    selectedIndex: Int,
    palette: KbdPalette,
    modifier: Modifier = Modifier,
    onSelect: (Int) -> Unit,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        options.forEachIndexed { idx, label ->
            val selected = idx == selectedIndex
            val shape = RoundedCornerShape(7.dp)
            val borderColor by animateColorAsState(
                targetValue = if (selected) palette.ledAccent else palette.keyBorder,
                animationSpec = tween(150),
                label = "segBorder",
            )
            val bgColor by animateColorAsState(
                targetValue = when {
                    selected && palette.isGlass -> palette.ledAccent.copy(alpha = 0.25f)
                    selected -> palette.surfaceAlt
                    else -> palette.surface
                },
                animationSpec = tween(150),
                label = "segBg",
            )
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(36.dp)
                    .clip(shape)
                    .background(bgColor)
                    .border(width = 0.75.dp, color = borderColor, shape = shape)
                    .clickable { onSelect(idx) },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = label,
                    fontFamily = DotoFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 10.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    color = if (selected) palette.ledAccent else palette.textSecondary,
                )
            }
        }
    }
}

@Composable
fun HardwareButton(
    label: String,
    palette: KbdPalette,
    primary: Boolean = false,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(8.dp)
    val scaleAnim = remember { Animatable(1f) }
    val scope = rememberCoroutineScope()
    val bgColor by animateColorAsState(
        targetValue = if (primary) palette.ledAccent else palette.surfaceAlt,
        animationSpec = tween(150),
        label = "btnBg",
    )

    Box(
        modifier = modifier
            .height(42.dp)
            .graphicsLayer {
                scaleX = scaleAnim.value
                scaleY = scaleAnim.value
            }
            .clip(shape)
            .background(bgColor)
            .border(0.75.dp, if (primary) palette.ledAccent else palette.keyBorder, shape)
            .pointerInput(onClick) {
                detectTapGestures(
                    onPress = {
                        scope.launch { scaleAnim.animateTo(0.95f, spring(stiffness = Spring.StiffnessHigh)) }
                        val released = tryAwaitRelease()
                        scope.launch { scaleAnim.animateTo(1f, spring(dampingRatio = 0.65f, stiffness = Spring.StiffnessHigh)) }
                        if (released) onClick()
                    },
                )
            }
            .padding(horizontal = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            fontFamily = DotoFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 11.sp,
            letterSpacing = 1.sp,
            maxLines = 1,
            color = if (primary) {
                if (palette.themeId == dev.kbd01.ime.data.prefs.KbdThemeId.NOTHING_LIGHT) Color.White else palette.background
            } else {
                palette.textPrimary
            },
        )
    }
}
