package dev.kbd01.ime.ui.keyboard

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.kbd01.ime.ui.theme.DotoFontFamily
import dev.kbd01.ime.ui.theme.JetBrainsMonoFontFamily
import dev.kbd01.ime.ui.theme.KbdPalette

/**
 * Persistent mini-notepad synced with companion VAULT tab via Room.
 * Because InputMethodService cannot focus an inner EditText seamlessly across apps,
 * tapping "EDIT" switches Monokey into scratchpad-route mode where keystrokes
 * append straight into this note without modifying the active host app!
 */
@Composable
fun ScratchpadPanel(
    text: String,
    captureTyping: Boolean,
    palette: KbdPalette,
    height: Dp,
    onToggleCapture: () -> Unit,
    onPasteToApp: () -> Unit,
    onClear: () -> Unit,
    onBackToKeys: () -> Unit,
) {
    val shape = RoundedCornerShape(8.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .height(height)
            .padding(horizontal = 6.dp, vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        PanelModeHeader(
            title = if (captureTyping) "SCRATCHPAD · EDIT" else "SCRATCHPAD · ${text.length}C",
            palette = palette,
            onBackToKeys = onBackToKeys,
            trailing = {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    ActionMiniChip(if (captureTyping) "STOP" else "EDIT", true, palette, onToggleCapture)
                    ActionMiniChip("PST", text.isNotEmpty(), palette, onPasteToApp)
                    ActionMiniChip("CLR", text.isNotEmpty(), palette, onClear)
                }
            },
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .clip(shape)
                .background(palette.surfaceAlt)
                .border(1.dp, if (captureTyping) palette.ledAccent else palette.keyBorder, shape)
                .padding(10.dp)
                .verticalScroll(rememberScrollState()),
        ) {
            Text(
                text = if (text.isEmpty()) "EMPTY DRAFT — TAP EDIT TO TYPE HERE OR PASTE FROM VAULT" else text,
                fontFamily = JetBrainsMonoFontFamily,
                fontSize = 13.sp,
                color = if (text.isEmpty()) palette.textMuted else palette.textPrimary,
            )
        }
    }
}
