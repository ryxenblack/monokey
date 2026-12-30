package dev.kbd01.ime.ui.keyboard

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.kbd01.ime.data.prefs.OneHandedMode
import dev.kbd01.ime.ui.theme.DotoFontFamily
import dev.kbd01.ime.ui.theme.KbdPalette

/**
 * Docks the keyboard to LEFT or RIGHT (~82% width) with a slim opposite-side thumb rail
 * to flip sides or return to full width.
 */
@Composable
fun OneHandedFrame(
    mode: OneHandedMode,
    palette: KbdPalette,
    onSetMode: (OneHandedMode) -> Unit,
    onOpenCursor: () -> Unit,
    onOpenClipboard: () -> Unit,
    content: @Composable () -> Unit,
) {
    if (mode == OneHandedMode.OFF) {
        content()
        return
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (mode == OneHandedMode.RIGHT) {
            ThumbRail(
                palette = palette,
                flipLabel = "◄",
                onFlip = { onSetMode(OneHandedMode.LEFT) },
                onExpand = { onSetMode(OneHandedMode.OFF) },
                onCursor = onOpenCursor,
                onClip = onOpenClipboard,
            )
        }

        Box(modifier = Modifier.weight(1f)) {
            content()
        }

        if (mode == OneHandedMode.LEFT) {
            ThumbRail(
                palette = palette,
                flipLabel = "►",
                onFlip = { onSetMode(OneHandedMode.RIGHT) },
                onExpand = { onSetMode(OneHandedMode.OFF) },
                onCursor = onOpenCursor,
                onClip = onOpenClipboard,
            )
        }
    }
}

@Composable
private fun ThumbRail(
    palette: KbdPalette,
    flipLabel: String,
    onFlip: () -> Unit,
    onExpand: () -> Unit,
    onCursor: () -> Unit,
    onClip: () -> Unit,
) {
    Column(
        modifier = Modifier
            .width(50.dp)
            .padding(horizontal = 4.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        RailBtn("FULL", palette, onExpand)
        RailBtn(flipLabel, palette, onFlip)
        RailBtn("CRS", palette, onCursor)
        RailBtn("CLP", palette, onClip)
    }
}

@Composable
private fun RailBtn(
    label: String,
    palette: KbdPalette,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(8.dp)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(38.dp)
            .clip(shape)
            .background(palette.surfaceAlt)
            .border(1.dp, palette.keyBorder, shape)
            .pointerInput(onClick) { detectTapGestures { onClick() } },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            fontFamily = DotoFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 10.sp,
            color = palette.textSecondary,
        )
    }
}
