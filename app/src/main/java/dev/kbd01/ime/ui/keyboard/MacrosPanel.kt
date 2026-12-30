package dev.kbd01.ime.ui.keyboard

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.kbd01.ime.mods.MacroDef
import dev.kbd01.ime.ui.theme.JetBrainsMonoFontFamily
import dev.kbd01.ime.ui.theme.KbdPalette
import dev.kbd01.ime.ui.theme.LocalLegendFont

@Composable
fun MacrosPanel(
    macros: List<MacroDef>,
    palette: KbdPalette,
    height: Dp,
    onRunMacro: (MacroDef) -> Unit,
    onBackToKeys: () -> Unit,
) {
    val legendFont = LocalLegendFont.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .height(height)
            .padding(horizontal = 6.dp, vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        PanelModeHeader(
            title = "MACROS · ${macros.size}",
            palette = palette,
            onBackToKeys = onBackToKeys,
        )

        if (macros.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    text = "NO MACROS ENABLED",
                    fontFamily = legendFont,
                    fontSize = 11.sp,
                    color = palette.textMuted,
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                items(macros, key = { it.id }) { m ->
                    val shape = RoundedCornerShape(7.dp)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(shape)
                            .background(palette.surfaceAlt)
                            .border(1.dp, palette.keyBorder, shape)
                            .pointerInput(m) { detectTapGestures { onRunMacro(m) } }
                            .padding(horizontal = 10.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = m.label,
                            fontFamily = legendFont,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            color = palette.ledAccent,
                        )
                        Text(
                            text = "${m.steps.size} STEP${if (m.steps.size == 1) "" else "S"}",
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 10.sp,
                            color = palette.textMuted,
                        )
                    }
                }
            }
        }
    }
}
