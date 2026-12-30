package dev.kbd01.ime.ui.keyboard

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.kbd01.ime.data.db.ClipboardPreview
import dev.kbd01.ime.ui.theme.DotoFontFamily
import dev.kbd01.ime.ui.theme.JetBrainsMonoFontFamily
import dev.kbd01.ime.ui.theme.KbdPalette

/**
 * 120 FPS Clipboard Panel rendering ONLY lightweight ClipboardPreview projections (first 180 chars).
 * Full text (even 100k+ chars) is fetched strictly when PASTE, CLEAN URL, or EDIT is tapped.
 */
@Composable
fun ClipboardPanel(
    items: List<ClipboardPreview>,
    palette: KbdPalette,
    height: Dp,
    onPaste: (Long, Boolean) -> Unit,
    onEdit: (Long) -> Unit,
    onTogglePin: (Long, Boolean) -> Unit,
    onDelete: (Long) -> Unit,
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
            title = "CLIPBOARD · ${items.size}",
            palette = palette,
            onBackToKeys = onBackToKeys,
        )

        if (items.isEmpty()) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "NO CLIPS SAVED",
                    fontFamily = DotoFontFamily,
                    fontSize = 11.sp,
                    color = palette.textMuted,
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                items(items = items, key = { it.id }) { clip ->
                    ClipboardCard(
                        clip = clip,
                        palette = palette,
                        onPaste = { onPaste(clip.id, false) },
                        onCleanPaste = { onPaste(clip.id, true) },
                        onEdit = { onEdit(clip.id) },
                        onTogglePin = { onTogglePin(clip.id, !clip.isPinned) },
                        onDelete = { onDelete(clip.id) },
                    )
                }
            }
        }
    }
}

@Composable
private fun ClipboardCard(
    clip: ClipboardPreview,
    palette: KbdPalette,
    onPaste: () -> Unit,
    onCleanPaste: () -> Unit,
    onEdit: () -> Unit,
    onTogglePin: () -> Unit,
    onDelete: () -> Unit,
) {
    val shape = RoundedCornerShape(8.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(palette.surfaceAlt)
            .border(
                width = 1.dp,
                color = if (clip.isPinned) palette.ledAccent.copy(alpha = 0.72f) else palette.keyBorder,
                shape = shape,
            )
            .clickable { onPaste() }
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(
            text = clip.previewText,
            fontFamily = JetBrainsMonoFontFamily,
            fontSize = 12.sp,
            color = palette.textPrimary,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = "${clip.charCount}C · ~${clip.approxTokens}T",
                fontFamily = DotoFontFamily,
                fontSize = 9.sp,
                color = palette.textMuted,
                modifier = Modifier.weight(1f),
            )
            if (clip.hasTrackers) {
                ClipActionBtn("CLEAN URL", highlight = true, palette = palette, onClick = onCleanPaste)
            }
            ClipActionBtn("PASTE", highlight = false, palette = palette, onClick = onPaste)
            ClipActionBtn("EDIT", highlight = false, palette = palette, onClick = onEdit)
            ClipActionBtn(if (clip.isPinned) "UNPIN" else "PIN", highlight = clip.isPinned, palette = palette, onClick = onTogglePin)
            ClipActionBtn("DEL", highlight = false, palette = palette, onClick = onDelete)
        }
    }
}

@Composable
private fun ClipActionBtn(
    label: String,
    highlight: Boolean,
    palette: KbdPalette,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(4.dp)
    Box(
        modifier = Modifier
            .clip(shape)
            .background(if (highlight) palette.ledAccent.copy(alpha = 0.16f) else palette.surface)
            .border(1.dp, if (highlight) palette.ledAccent else palette.keyBorder, shape)
            .clickable { onClick() }
            .padding(horizontal = 6.dp, vertical = 3.dp),
    ) {
        Text(
            text = label,
            fontFamily = DotoFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 9.sp,
            color = if (highlight) palette.ledAccent else palette.textSecondary,
        )
    }
}
