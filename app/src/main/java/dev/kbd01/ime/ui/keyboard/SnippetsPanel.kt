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
import dev.kbd01.ime.data.db.SnippetEntity
import dev.kbd01.ime.engine.SnippetExpander
import dev.kbd01.ime.ui.theme.DotoFontFamily
import dev.kbd01.ime.ui.theme.JetBrainsMonoFontFamily
import dev.kbd01.ime.ui.theme.KbdPalette

@Composable
fun SnippetsPanel(
    snippets: List<SnippetEntity>,
    palette: KbdPalette,
    height: Dp,
    onInsert: (String) -> Unit,
    onOpenVault: () -> Unit,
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
            title = "SNIPPETS · ${snippets.size}",
            palette = palette,
            onBackToKeys = onBackToKeys,
            trailing = { ActionMiniChip("MANAGE", enabled = true, palette = palette, onClick = onOpenVault) },
        )

        if (snippets.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    text = "NO SNIPPETS",
                    fontFamily = DotoFontFamily,
                    fontSize = 11.sp,
                    color = palette.textMuted,
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                items(items = snippets, key = { it.id }) { snippet ->
                    val resolved = SnippetExpander.resolveExpansion(snippet)
                    val shape = RoundedCornerShape(7.dp)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(shape)
                            .background(palette.surfaceAlt)
                            .border(1.dp, palette.keyBorder, shape)
                            .clickable { onInsert(resolved) }
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            text = snippet.trigger,
                            fontFamily = DotoFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            color = palette.ledAccent,
                        )
                        Text(
                            text = resolved,
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 12.sp,
                            color = palette.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }
    }
}
