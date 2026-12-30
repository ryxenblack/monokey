package dev.kbd01.ime.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import dev.kbd01.ime.data.prefs.BlurAccent
import dev.kbd01.ime.data.prefs.DotGridDensity
import dev.kbd01.ime.data.prefs.KbdSettings
import dev.kbd01.ime.data.prefs.KbdThemeId
import dev.kbd01.ime.data.prefs.KeycapStyle
import dev.kbd01.ime.mods.ThemeMod

@Immutable
data class KbdPalette(
    val themeId: KbdThemeId,
    val isLight: Boolean,
    val background: Color,
    val surface: Color,
    val surfaceAlt: Color,
    val keyBg: Color,
    val keyFuncBg: Color,
    val keyPressedBg: Color,
    val keyBorder: Color,
    val keyInnerHighlight: Color,
    val keyShadowLip: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textMuted: Color,
    val ledAccent: Color,
    val blurAccent: Color,
    val blurIntensity: Float,
    val dotColor: Color,
    val dotSpacingDp: Float,
    val dotAlpha: Float,
    val dotGridDensity: DotGridDensity,
    val keycapStyle: KeycapStyle,
    val keyCornerRadiusDp: Float,
    val keyBorderWidthDp: Float,
    val keyHeightDp: Float,
    val horizontalKeyGapDp: Float,
    val verticalRowGapDp: Float,
    val bottomChinPaddingDp: Float,
    val keyLegendScale: Float,
    val isGlass: Boolean,
    val isAmberGlow: Boolean,
)

fun parseHexColor(hex: String, fallback: Color): Color {
    return runCatching {
        val clean = hex.trim().removePrefix("#")
        val value = when (clean.length) {
            6 -> 0xFF000000L or clean.toLong(16)
            8 -> clean.toLong(16)
            else -> return fallback
        }
        Color(value)
    }.getOrDefault(fallback)
}

fun KbdSettings.toPalette(activeThemeMod: ThemeMod? = null): KbdPalette {
    if (activeThemeMod != null) {
        val bg = parseHexColor(activeThemeMod.bgHex, Color(0xFF000000))
        val keyBgRaw = parseHexColor(activeThemeMod.keyBgHex, Color(0xFF161616))
        val glass = activeThemeMod.glassAlpha.coerceIn(0.1f, 1f)
        val keyBg = if (glass < 0.99f) keyBgRaw.copy(alpha = glass) else keyBgRaw
        val pressed = parseHexColor(activeThemeMod.keyPressedHex, Color(0xFF222222))
        val border = parseHexColor(activeThemeMod.keyBorderHex, Color(0xFF262626))
        val text = parseHexColor(activeThemeMod.textHex, Color(0xFFF5F5F2))
        val accent = parseHexColor(activeThemeMod.accentHex, Color(0xFFD71921))
        val led = parseHexColor(activeThemeMod.ledHex, accent)
        val lum = 0.299f * bg.red + 0.587f * bg.green + 0.114f * bg.blue
        val isLight = lum > 0.55f
        return KbdPalette(
            themeId = themeId,
            isLight = isLight,
            background = bg,
            surface = if (isLight) Color(0xFFECECE6) else Color(0xFF0C0C0C).compositeOverSafe(bg, 0.72f),
            surfaceAlt = keyBgRaw,
            keyBg = keyBg,
            keyFuncBg = keyBg.copy(alpha = (glass * 0.85f).coerceIn(0.1f, 1f)),
            keyPressedBg = pressed,
            keyBorder = border,
            keyInnerHighlight = if (isLight) Color.White.copy(alpha = 0.5f) else Color.White.copy(alpha = if (glass < 0.9f) 0.35f else 0.08f),
            keyShadowLip = if (isLight) border else Color.Black.copy(alpha = 0.55f),
            textPrimary = text,
            textSecondary = text.copy(alpha = 0.72f),
            textMuted = text.copy(alpha = 0.42f),
            ledAccent = led,
            blurAccent = accent,
            blurIntensity = (activeThemeMod.blurRadiusDp / 100f).coerceIn(0f, 1f),
            dotColor = if (isLight) Color(0xFF111111) else text,
            dotSpacingDp = activeThemeMod.dotGridSpacingDp,
            dotAlpha = activeThemeMod.dotGridAlpha.coerceIn(0f, 1f),
            dotGridDensity = dotGridDensity,
            keycapStyle = keycapStyle,
            keyCornerRadiusDp = activeThemeMod.keyCornerRadiusDp.coerceIn(0f, 20f),
            keyBorderWidthDp = activeThemeMod.keyBorderWidthDp.coerceIn(0f, 4f),
            keyHeightDp = keyHeightDp,
            horizontalKeyGapDp = horizontalKeyGapDp,
            verticalRowGapDp = verticalRowGapDp,
            bottomChinPaddingDp = bottomChinPaddingDp,
            keyLegendScale = keyLegendScale,
            isGlass = glass < 0.95f,
            isAmberGlow = activeThemeMod.textHex.equals("#FFB000", ignoreCase = true),
        )
    }

    val accentColor = Color(blurAccent.argb)
    return when (themeId) {
        // Refined elevation: #000000 canvas -> #0C0C0C panel -> #161616 keycap -> #222222 pressed
        KbdThemeId.NOTHING_DARK -> KbdPalette(
            themeId = themeId,
            isLight = false,
            background = Color(0xFF000000),
            surface = Color(0xFF0C0C0C),
            surfaceAlt = Color(0xFF121212),
            keyBg = Color(0xFF161616),
            keyFuncBg = Color(0xFF101010),
            keyPressedBg = Color(0xFF222222),
            keyBorder = Color(0xFF262626),
            keyInnerHighlight = Color.White.copy(alpha = 0.08f),
            keyShadowLip = Color(0xFF060606),
            textPrimary = Color(0xFFF5F5F2),
            textSecondary = Color(0xFFA0A0A0),
            textMuted = Color(0xFF6B6B6B),
            ledAccent = if (blurAccent == BlurAccent.PURE_MONO) Color(0xFFF5F5F2) else accentColor,
            blurAccent = accentColor,
            blurIntensity = blurIntensity,
            dotColor = Color(0xFFFFFFFF),
            dotSpacingDp = dotGridDensity.stepDp,
            dotAlpha = dotGridDensity.alpha,
            dotGridDensity = dotGridDensity,
            keycapStyle = keycapStyle,
            keyCornerRadiusDp = keyCornerRadiusDp,
            keyBorderWidthDp = 0.75f,
            keyHeightDp = keyHeightDp,
            horizontalKeyGapDp = horizontalKeyGapDp,
            verticalRowGapDp = verticalRowGapDp,
            bottomChinPaddingDp = bottomChinPaddingDp,
            keyLegendScale = keyLegendScale,
            isGlass = false,
            isAmberGlow = false,
        )

        KbdThemeId.NOTHING_LIGHT -> KbdPalette(
            themeId = themeId,
            isLight = true,
            background = Color(0xFFF4F4F0),
            surface = Color(0xFFECECE6),
            surfaceAlt = Color(0xFFE4E4DE),
            keyBg = Color(0xFFFFFFFF),
            keyFuncBg = Color(0xFFE3E3DD),
            keyPressedBg = Color(0xFFD6D6CF),
            keyBorder = Color(0xFFCACAC2),
            keyInnerHighlight = Color.White.copy(alpha = 0.65f),
            keyShadowLip = Color(0xFFC4C4BC),
            textPrimary = Color(0xFF111111),
            textSecondary = Color(0xFF4F4F4A),
            textMuted = Color(0xFF82827B),
            ledAccent = if (blurAccent == BlurAccent.PURE_MONO) Color(0xFF111111) else accentColor,
            blurAccent = accentColor,
            blurIntensity = blurIntensity,
            dotColor = Color(0xFF111111),
            dotSpacingDp = dotGridDensity.stepDp,
            dotAlpha = dotGridDensity.alpha,
            dotGridDensity = dotGridDensity,
            keycapStyle = keycapStyle,
            keyCornerRadiusDp = keyCornerRadiusDp,
            keyBorderWidthDp = 0.75f,
            keyHeightDp = keyHeightDp,
            horizontalKeyGapDp = horizontalKeyGapDp,
            verticalRowGapDp = verticalRowGapDp,
            bottomChinPaddingDp = bottomChinPaddingDp,
            keyLegendScale = keyLegendScale,
            isGlass = false,
            isAmberGlow = false,
        )

        KbdThemeId.FIELD_AMBER -> {
            val amber = Color(0xFFFFB000)
            val tint = if (blurAccent == BlurAccent.RED) amber else accentColor
            KbdPalette(
                themeId = themeId,
                isLight = false,
                background = Color(0xFF12100E),
                surface = Color(0xFF181410),
                surfaceAlt = Color(0xFF201A14),
                keyBg = Color(0xFF1B1713),
                keyFuncBg = Color(0xFF15120E),
                keyPressedBg = Color(0xFF2E251A),
                keyBorder = Color(0xFF3A2E1E),
                keyInnerHighlight = Color(0xFFFFB000).copy(alpha = 0.08f),
                keyShadowLip = Color(0xFF0B0907),
                textPrimary = amber,
                textSecondary = Color(0xFFC98B0A),
                textMuted = Color(0xFF7D5915),
                ledAccent = amber,
                blurAccent = tint,
                blurIntensity = blurIntensity,
                dotColor = amber,
                dotSpacingDp = dotGridDensity.stepDp,
                dotAlpha = dotGridDensity.alpha * 0.95f,
                dotGridDensity = dotGridDensity,
                keycapStyle = keycapStyle,
                keyCornerRadiusDp = keyCornerRadiusDp,
                keyBorderWidthDp = 0.75f,
                keyHeightDp = keyHeightDp,
                horizontalKeyGapDp = horizontalKeyGapDp,
                verticalRowGapDp = verticalRowGapDp,
                bottomChinPaddingDp = bottomChinPaddingDp,
                keyLegendScale = keyLegendScale,
                isGlass = false,
                isAmberGlow = true,
            )
        }

        KbdThemeId.GLYPH_GLASS -> KbdPalette(
            themeId = themeId,
            isLight = false,
            background = Color(0xFF06070A),
            surface = Color(0x66101218),
            surfaceAlt = Color(0x551A1E28),
            keyBg = Color(0xFF1E222B).copy(alpha = 0.35f),
            keyFuncBg = Color(0xFF11141B).copy(alpha = 0.35f),
            keyPressedBg = Color(0xFFFFFFFF).copy(alpha = 0.22f),
            keyBorder = Color(0xFFFFFFFF).copy(alpha = 0.20f),
            keyInnerHighlight = Color(0xFFFFFFFF).copy(alpha = 0.32f),
            keyShadowLip = Color(0xFF000000).copy(alpha = 0.45f),
            textPrimary = Color(0xFFF6F7F9),
            textSecondary = Color(0xFFB5BDC9),
            textMuted = Color(0xFF767F8E),
            ledAccent = if (blurAccent == BlurAccent.PURE_MONO) Color(0xFFFFFFFF) else accentColor,
            blurAccent = accentColor,
            blurIntensity = blurIntensity.coerceAtLeast(0.18f),
            dotColor = Color(0xFFFFFFFF),
            dotSpacingDp = dotGridDensity.stepDp,
            dotAlpha = dotGridDensity.alpha,
            dotGridDensity = dotGridDensity,
            keycapStyle = keycapStyle,
            keyCornerRadiusDp = keyCornerRadiusDp,
            keyBorderWidthDp = 0.75f,
            keyHeightDp = keyHeightDp,
            horizontalKeyGapDp = horizontalKeyGapDp,
            verticalRowGapDp = verticalRowGapDp,
            bottomChinPaddingDp = bottomChinPaddingDp,
            keyLegendScale = keyLegendScale,
            isGlass = true,
            isAmberGlow = false,
        )
    }
}

private fun Color.compositeOverSafe(base: Color, alphaOverride: Float): Color {
    val a = alphaOverride.coerceIn(0f, 1f)
    return Color(
        red = red * a + base.red * (1f - a),
        green = green * a + base.green * (1f - a),
        blue = blue * a + base.blue * (1f - a),
        alpha = 1f,
    )
}
