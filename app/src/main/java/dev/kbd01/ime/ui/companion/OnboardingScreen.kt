package dev.kbd01.ime.ui.companion

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.kbd01.ime.data.prefs.KbdThemeId
import dev.kbd01.ime.ui.theme.DotoFontFamily
import dev.kbd01.ime.ui.theme.JetBrainsMonoFontFamily
import dev.kbd01.ime.ui.theme.KbdPalette

/**
 * 4-step Nothing OS dot-matrix Welcome & Setup onboarding flow:
 *   Step 0: Welcome (icon, summary, OFFLINE · 0 PERMS badge, GET STARTED)
 *   Step 1: Enable Monokey (live ENABLED/NOT ENABLED LED + Input Method Settings)
 *   Step 2: Switch Active Keyboard (live ACTIVE/INACTIVE LED + InputMethodPicker)
 *   Step 3: Quick Test & Starter Theme picker -> OPEN MONOKEY
 */
@Composable
fun OnboardingScreen(
    palette: KbdPalette,
    currentThemeId: KbdThemeId,
    isEnabled: Boolean,
    isDefault: Boolean,
    onOpenImeSettings: () -> Unit,
    onShowPicker: () -> Unit,
    onSelectTheme: (KbdThemeId) -> Unit,
    onFinish: () -> Unit,
) {
    var step by remember { mutableIntStateOf(0) }
    var testText by remember { mutableStateOf("") }

    // Smoothly auto-advance when user enables or activates Monokey externally
    LaunchedEffect(isEnabled, isDefault) {
        if (step == 1 && isEnabled) step = 2
        if (step == 2 && isDefault) step = 3
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 22.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        // Top progress dots + SKIP
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                repeat(4) { i ->
                    val width by animateDpAsState(
                        targetValue = if (i == step) 20.dp else 6.dp,
                        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                        label = "stepDotW",
                    )
                    Box(
                        modifier = Modifier
                            .height(6.dp)
                            .width(width)
                            .clip(CircleShape)
                            .background(if (i <= step) palette.ledAccent else palette.keyBorder),
                    )
                }
            }
            Text(
                text = "SKIP",
                fontFamily = DotoFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 10.sp,
                letterSpacing = 1.sp,
                color = palette.textMuted,
                modifier = Modifier
                    .clickable { onFinish() }
                    .padding(horizontal = 8.dp, vertical = 6.dp),
            )
        }

        // Animated 4-step body
        AnimatedContent(
            targetState = step,
            transitionSpec = {
                val forward = targetState >= initialState
                (fadeIn(tween(200)) + slideInHorizontally(tween(220)) { if (forward) it / 8 else -it / 8 }) togetherWith
                    (fadeOut(tween(140)) + slideOutHorizontally(tween(180)) { if (forward) -it / 8 else it / 8 })
            },
            label = "onboardingStep",
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
        ) { current ->
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                when (current) {
                    0 -> StepWelcome(palette)
                    1 -> StepEnable(palette, isEnabled, onOpenImeSettings)
                    2 -> StepSwitch(palette, isDefault, onShowPicker)
                    else -> StepQuickTest(palette, currentThemeId, testText, { testText = it }, onSelectTheme)
                }
            }
        }

        // Bottom navigation actions
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (step > 0) {
                HardwareButton(
                    label = "BACK",
                    palette = palette,
                    primary = false,
                    modifier = Modifier.weight(0.4f),
                    onClick = { step-- },
                )
            }
            val primaryLabel = when (step) {
                0 -> "GET STARTED"
                1 -> if (isEnabled) "CONTINUE" else "NEXT"
                2 -> if (isDefault) "CONTINUE" else "NEXT"
                else -> "OPEN MONOKEY"
            }
            HardwareButton(
                label = primaryLabel,
                palette = palette,
                primary = true,
                modifier = Modifier.weight(1f),
                onClick = {
                    if (step < 3) step++ else onFinish()
                },
            )
        }
    }
}

@Composable
private fun StepWelcome(palette: KbdPalette) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        // Minimalist dot-matrix Monokey keycap glyph
        Box(
            modifier = Modifier
                .size(92.dp)
                .drawWithCache {
                    val cr = CornerRadius(14.dp.toPx(), 14.dp.toPx())
                    val stroke = Stroke(width = 1.6.dp.toPx())
                    val bg = palette.keyBg
                    val border = palette.textPrimary
                    val led = palette.ledAccent
                    val dot = palette.textPrimary
                    val cx = size.width * 0.5f
                    val cy = size.height * 0.52f
                    val p = 8.dp.toPx()
                    val r = 2.6.dp.toPx()
                    val mDots = listOf(
                        Offset(cx - 2 * p, cy - 2 * p), Offset(cx + 2 * p, cy - 2 * p),
                        Offset(cx - 2 * p, cy - p), Offset(cx - p, cy - p), Offset(cx + p, cy - p), Offset(cx + 2 * p, cy - p),
                        Offset(cx - 2 * p, cy), Offset(cx, cy), Offset(cx + 2 * p, cy),
                        Offset(cx - 2 * p, cy + p), Offset(cx + 2 * p, cy + p),
                        Offset(cx - 2 * p, cy + 2 * p), Offset(cx + 2 * p, cy + 2 * p),
                    )
                    onDrawBehind {
                        drawRoundRect(color = bg, cornerRadius = cr)
                        drawRoundRect(color = border, cornerRadius = cr, style = stroke)
                        drawCircle(color = led, radius = 3.5.dp.toPx(), center = Offset(size.width - 14.dp.toPx(), 14.dp.toPx()))
                        mDots.forEach { drawCircle(color = dot, radius = r, center = it) }
                    }
                },
        )

        Text(
            text = "MONOKEY",
            fontFamily = DotoFontFamily,
            fontWeight = FontWeight.ExtraBold,
            fontSize = 32.sp,
            letterSpacing = 4.sp,
            color = palette.textPrimary,
        )
        Text(
            text = "100% offline. Dot-matrix. Moddable.",
            fontFamily = JetBrainsMonoFontFamily,
            fontSize = 13.sp,
            color = palette.textSecondary,
            textAlign = TextAlign.Center,
        )
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(20.dp))
                .background(palette.surface)
                .border(0.75.dp, palette.keyBorder, RoundedCornerShape(20.dp))
                .padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp),
        ) {
            Box(modifier = Modifier.size(6.dp).clip(CircleShape).background(Color(0xFF2ECC71)))
            Text(
                text = "OFFLINE · 0 PERMS",
                fontFamily = DotoFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 10.sp,
                letterSpacing = 1.sp,
                color = palette.textPrimary,
            )
        }
    }
}

@Composable
private fun StepEnable(
    palette: KbdPalette,
    isEnabled: Boolean,
    onOpenImeSettings: () -> Unit,
) {
    HardwareCard(palette = palette, highlightBorder = !isEnabled) {
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            StatusRow(
                stepLabel = "STEP 02 · SYSTEM ENABLE",
                statusLabel = if (isEnabled) "ENABLED" else "NOT ENABLED",
                active = isEnabled,
                palette = palette,
            )
            Text(
                text = "Turn on Monokey in Android Input Method settings. It requests zero internet permission.",
                fontFamily = JetBrainsMonoFontFamily,
                fontSize = 12.sp,
                lineHeight = 18.sp,
                color = palette.textSecondary,
            )
            HardwareButton(
                label = if (isEnabled) "OPEN SETTINGS (ENABLED ✓)" else "ENABLE IN SETTINGS",
                palette = palette,
                primary = !isEnabled,
                modifier = Modifier.fillMaxWidth(),
                onClick = onOpenImeSettings,
            )
        }
    }
}

@Composable
private fun StepSwitch(
    palette: KbdPalette,
    isDefault: Boolean,
    onShowPicker: () -> Unit,
) {
    HardwareCard(palette = palette, highlightBorder = !isDefault) {
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            StatusRow(
                stepLabel = "STEP 03 · SET ACTIVE",
                statusLabel = if (isDefault) "ACTIVE" else "INACTIVE",
                active = isDefault,
                palette = palette,
            )
            Text(
                text = "Select Monokey as your active keyboard from the Android input picker.",
                fontFamily = JetBrainsMonoFontFamily,
                fontSize = 12.sp,
                lineHeight = 18.sp,
                color = palette.textSecondary,
            )
            HardwareButton(
                label = if (isDefault) "MONOKEY ACTIVE ✓" else "SWITCH TO MONOKEY",
                palette = palette,
                primary = !isDefault,
                modifier = Modifier.fillMaxWidth(),
                onClick = onShowPicker,
            )
        }
    }
}

@Composable
private fun StepQuickTest(
    palette: KbdPalette,
    currentThemeId: KbdThemeId,
    testText: String,
    onTestChange: (String) -> Unit,
    onSelectTheme: (KbdThemeId) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        SectionLabel("STEP 04 · TEST & STARTER THEME", palette)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(92.dp)
                .clip(RoundedCornerShape(9.dp))
                .background(palette.surface)
                .border(0.75.dp, palette.keyBorder, RoundedCornerShape(9.dp))
                .padding(12.dp),
        ) {
            if (testText.isEmpty()) {
                Text(
                    text = "Tap here to type with Monokey. Try 450*1.18= or ;date + Space.",
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 12.sp,
                    color = palette.textMuted,
                )
            }
            BasicTextField(
                value = testText,
                onValueChange = onTestChange,
                textStyle = TextStyle(fontFamily = JetBrainsMonoFontFamily, fontSize = 13.sp, color = palette.textPrimary),
                cursorBrush = SolidColor(palette.ledAccent),
                modifier = Modifier.fillMaxSize(),
            )
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            StarterThemePill("NOTHING DARK", KbdThemeId.NOTHING_DARK, currentThemeId, palette, Modifier.weight(1f), onSelectTheme)
            StarterThemePill("NOTHING LIGHT", KbdThemeId.NOTHING_LIGHT, currentThemeId, palette, Modifier.weight(1f), onSelectTheme)
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            StarterThemePill("FIELD AMBER", KbdThemeId.FIELD_AMBER, currentThemeId, palette, Modifier.weight(1f), onSelectTheme)
            StarterThemePill("GLYPH GLASS", KbdThemeId.GLYPH_GLASS, currentThemeId, palette, Modifier.weight(1f), onSelectTheme)
        }
        Spacer(modifier = Modifier.height(2.dp))
    }
}

@Composable
private fun StarterThemePill(
    label: String,
    id: KbdThemeId,
    selectedId: KbdThemeId,
    palette: KbdPalette,
    modifier: Modifier,
    onSelect: (KbdThemeId) -> Unit,
) {
    val selected = id == selectedId
    val shape = RoundedCornerShape(8.dp)
    val dotColor = when (id) {
        KbdThemeId.NOTHING_DARK -> Color(0xFFD71921)
        KbdThemeId.NOTHING_LIGHT -> Color(0xFFF4F4F0)
        KbdThemeId.FIELD_AMBER -> Color(0xFFFFB000)
        KbdThemeId.GLYPH_GLASS -> Color(0xFF4285F4)
    }
    Row(
        modifier = modifier
            .clip(shape)
            .background(if (selected) palette.surfaceAlt else palette.surface)
            .border(0.75.dp, if (selected) palette.ledAccent else palette.keyBorder, shape)
            .clickable { onSelect(id) }
            .padding(horizontal = 10.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(dotColor).border(0.5.dp, palette.keyBorder, CircleShape))
        Text(
            text = label,
            fontFamily = DotoFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 9.5.sp,
            color = if (selected) palette.ledAccent else palette.textPrimary,
            maxLines = 1,
        )
    }
}

@Composable
private fun StatusRow(
    stepLabel: String,
    statusLabel: String,
    active: Boolean,
    palette: KbdPalette,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(text = stepLabel, fontFamily = DotoFontFamily, fontSize = 10.sp, color = palette.textMuted)
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(if (active) Color(0xFF2ECC71) else palette.ledAccent),
            )
            Text(
                text = statusLabel,
                fontFamily = DotoFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 10.sp,
                color = if (active) Color(0xFF2ECC71) else palette.ledAccent,
            )
        }
    }
}
