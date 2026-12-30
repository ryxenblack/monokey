package dev.kbd01.ime.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.text.font.FontFamily
import dev.kbd01.ime.data.prefs.KbdSettings
import dev.kbd01.ime.mods.ThemeMod

val LocalKbdPalette = staticCompositionLocalOf {
    KbdSettings().toPalette()
}

val LocalLegendFont = staticCompositionLocalOf<FontFamily> {
    DotoFontFamily
}

@Composable
fun KbdTheme(
    settings: KbdSettings,
    activeThemeMod: ThemeMod? = null,
    content: @Composable () -> Unit,
) {
    val palette = remember(settings, activeThemeMod) { settings.toPalette(activeThemeMod) }
    val legendFont = remember(settings.fontPreset, settings.customFontPath) {
        resolveLegendFont(settings.fontPreset, settings.customFontPath)
    }
    CompositionLocalProvider(
        LocalKbdPalette provides palette,
        LocalLegendFont provides legendFont,
    ) {
        content()
    }
}
