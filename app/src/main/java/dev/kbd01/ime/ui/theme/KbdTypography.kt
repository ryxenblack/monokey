package dev.kbd01.ime.ui.theme

import android.graphics.Typeface
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import dev.kbd01.ime.R
import dev.kbd01.ime.data.prefs.FontPreset
import java.io.File

@OptIn(ExperimentalTextApi::class)
val DotoFontFamily: FontFamily = FontFamily(
    Font(
        resId = R.font.doto,
        weight = FontWeight.Normal,
        style = FontStyle.Normal,
        variationSettings = FontVariation.Settings(
            FontVariation.weight(500),
            FontVariation.Setting("ROND", 100f),
        ),
    ),
    Font(
        resId = R.font.doto,
        weight = FontWeight.Medium,
        style = FontStyle.Normal,
        variationSettings = FontVariation.Settings(
            FontVariation.weight(600),
            FontVariation.Setting("ROND", 100f),
        ),
    ),
    Font(
        resId = R.font.doto,
        weight = FontWeight.SemiBold,
        style = FontStyle.Normal,
        variationSettings = FontVariation.Settings(
            FontVariation.weight(700),
            FontVariation.Setting("ROND", 100f),
        ),
    ),
    Font(
        resId = R.font.doto,
        weight = FontWeight.Bold,
        style = FontStyle.Normal,
        variationSettings = FontVariation.Settings(
            FontVariation.weight(800),
            FontVariation.Setting("ROND", 100f),
        ),
    ),
    Font(
        resId = R.font.doto,
        weight = FontWeight.ExtraBold,
        style = FontStyle.Normal,
        variationSettings = FontVariation.Settings(
            FontVariation.weight(900),
            FontVariation.Setting("ROND", 100f),
        ),
    ),
)

@OptIn(ExperimentalTextApi::class)
val JetBrainsMonoFontFamily: FontFamily = FontFamily(
    Font(
        resId = R.font.jetbrains_mono,
        weight = FontWeight.Normal,
        style = FontStyle.Normal,
        variationSettings = FontVariation.Settings(FontVariation.weight(400)),
    ),
    Font(
        resId = R.font.jetbrains_mono,
        weight = FontWeight.Medium,
        style = FontStyle.Normal,
        variationSettings = FontVariation.Settings(FontVariation.weight(500)),
    ),
    Font(
        resId = R.font.jetbrains_mono,
        weight = FontWeight.SemiBold,
        style = FontStyle.Normal,
        variationSettings = FontVariation.Settings(FontVariation.weight(600)),
    ),
    Font(
        resId = R.font.jetbrains_mono,
        weight = FontWeight.Bold,
        style = FontStyle.Normal,
        variationSettings = FontVariation.Settings(FontVariation.weight(700)),
    ),
    Font(
        resId = R.font.jetbrains_mono_italic,
        weight = FontWeight.Normal,
        style = FontStyle.Italic,
        variationSettings = FontVariation.Settings(FontVariation.weight(400)),
    ),
)

private val customFontCache = HashMap<String, FontFamily>()

fun resolveLegendFont(preset: FontPreset, customPath: String): FontFamily {
    return when (preset) {
        FontPreset.DOTO -> DotoFontFamily
        FontPreset.JETBRAINS_MONO -> JetBrainsMonoFontFamily
        FontPreset.SYSTEM_MONO -> FontFamily.Monospace
        FontPreset.CUSTOM -> {
            if (customPath.isBlank()) return DotoFontFamily
            synchronized(customFontCache) {
                customFontCache[customPath]?.let { return it }
                val file = File(customPath)
                if (!file.exists()) return DotoFontFamily
                return runCatching {
                    val tf = Typeface.createFromFile(file)
                    FontFamily(tf).also { customFontCache[customPath] = it }
                }.getOrDefault(DotoFontFamily)
            }
        }
    }
}
