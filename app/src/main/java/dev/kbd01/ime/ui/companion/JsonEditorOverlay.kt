package dev.kbd01.ime.ui.companion

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.graphics.graphicsLayer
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.kbd01.ime.mods.ModCategory
import dev.kbd01.ime.mods.ModError
import dev.kbd01.ime.mods.ModValidationResult
import dev.kbd01.ime.mods.ModValidator
import dev.kbd01.ime.ui.theme.DotoFontFamily
import dev.kbd01.ime.ui.theme.JetBrainsMonoFontFamily
import dev.kbd01.ime.ui.theme.KbdPalette

/**
 * In-app live monospace JSON editor modal with exact line/field schema validation.
 */
@Composable
fun JsonEditorOverlay(
    title: String,
    category: ModCategory,
    initialJson: String,
    palette: KbdPalette,
    onResetDefault: (() -> String)? = null,
    onSave: ((String) -> Unit)? = null,
    onClose: () -> Unit,
) {
    var draft by remember(initialJson) { mutableStateOf(initialJson) }

    val validationErrors: List<ModError> = remember(draft, category) {
        when (category) {
            ModCategory.LAYOUT -> (ModValidator.parseLayoutMod(draft) as? ModValidationResult.Err)?.errors.orEmpty()
            ModCategory.THEME -> (ModValidator.parseThemeMod(draft) as? ModValidationResult.Err)?.errors.orEmpty()
            ModCategory.MACRO -> (ModValidator.parseMacroMod(draft) as? ModValidationResult.Err)?.errors.orEmpty()
            ModCategory.SOUND -> (ModValidator.parseSoundPackMod(draft) as? ModValidationResult.Err)?.errors.orEmpty()
            ModCategory.PACK -> emptyList()
        }
    }
    val isValid = validationErrors.isEmpty()
    val entrance = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        entrance.animateTo(1f, spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow))
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer { alpha = entrance.value }
            .background(Color.Black.copy(alpha = 0.80f))
            .padding(14.dp),
    ) {
        val shape = RoundedCornerShape(12.dp)
        Column(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val p = entrance.value
                    translationY = (1f - p) * 28f
                    scaleX = 0.97f + 0.03f * p
                    scaleY = 0.97f + 0.03f * p
                }
                .clip(shape)
                .background(palette.surface)
                .border(1.dp, if (isValid) palette.keyBorder else palette.ledAccent, shape)
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title.uppercase(),
                        fontFamily = DotoFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        color = palette.textPrimary,
                    )
                    Text(
                        text = if (isValid) "SCHEMA OK" else "${validationErrors.size} ERROR${if (validationErrors.size == 1) "" else "S"}",
                        fontFamily = DotoFontFamily,
                        fontSize = 9.sp,
                        color = if (isValid) Color(0xFF2ECC71) else palette.ledAccent,
                    )
                }
                if (onResetDefault != null) {
                    Text(
                        text = "RESET",
                        fontFamily = DotoFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.sp,
                        color = palette.textSecondary,
                        modifier = Modifier
                            .clip(RoundedCornerShape(5.dp))
                            .border(1.dp, palette.keyBorder, RoundedCornerShape(5.dp))
                            .clickable { draft = onResetDefault() }
                            .padding(horizontal = 8.dp, vertical = 5.dp),
                    )
                }
            }

            // Live editable monospace JSON surface
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .clip(RoundedCornerShape(8.dp))
                    .background(palette.background)
                    .border(1.dp, palette.keyBorder, RoundedCornerShape(8.dp))
                    .verticalScroll(rememberScrollState())
                    .padding(10.dp),
            ) {
                BasicTextField(
                    value = draft,
                    onValueChange = { if (onSave != null) draft = it },
                    textStyle = TextStyle(
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 11.5.sp,
                        lineHeight = 16.sp,
                        color = palette.textPrimary,
                    ),
                    cursorBrush = SolidColor(palette.ledAccent),
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            if (validationErrors.isNotEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(68.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(palette.ledAccent.copy(alpha = 0.12f))
                        .border(1.dp, palette.ledAccent.copy(alpha = 0.6f), RoundedCornerShape(6.dp))
                        .verticalScroll(rememberScrollState())
                        .padding(8.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    validationErrors.forEach { err ->
                        Text(
                            text = err.toString(),
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 10.sp,
                            color = palette.ledAccent,
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                HardwareButton(
                    label = "CLOSE",
                    palette = palette,
                    primary = false,
                    modifier = Modifier.weight(1f),
                    onClick = onClose,
                )
                if (onSave != null) {
                    HardwareButton(
                        label = "SAVE MOD",
                        palette = palette,
                        primary = isValid,
                        modifier = Modifier.weight(1f),
                        onClick = { if (isValid) onSave(draft) },
                    )
                }
            }
        }
    }
}
