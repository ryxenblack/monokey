package dev.kbd01.ime.mods

import androidx.compose.runtime.Immutable

enum class ModCategory(val label: String) {
    LAYOUT("LAYOUTS"),
    THEME("THEMES"),
    SOUND("SOUNDS"),
    MACRO("MACROS"),
    PACK("PACKS"),
}

@Immutable
data class ModError(
    val line: Int,
    val field: String,
    val message: String,
) {
    override fun toString(): String = "L$line [$field]: $message"
}

sealed class ModValidationResult<out T> {
    data class Ok<T>(val value: T) : ModValidationResult<T>()
    data class Err(val errors: List<ModError>) : ModValidationResult<Nothing>()
}

@Immutable
data class LayoutKey(
    val label: String,
    val output: String = "",
    val longPress: String = "",
    val widthWeight: Float = 1f,
    val action: String = "NONE",
)

@Immutable
data class LayoutRow(
    val keys: List<LayoutKey>,
)

@Immutable
data class LayoutMod(
    val id: String,
    val name: String,
    val author: String = "Local",
    val version: String = "1.0.0",
    val description: String = "",
    val showUtilityRow: Boolean = false,
    val rows: List<LayoutRow>,
)

@Immutable
data class ThemeMod(
    val id: String,
    val name: String,
    val author: String = "Local",
    val version: String = "1.0.0",
    val description: String = "",
    val bgHex: String = "#000000",
    val keyBgHex: String = "#161616",
    val keyPressedHex: String = "#222222",
    val keyBorderHex: String = "#262626",
    val textHex: String = "#F5F5F2",
    val accentHex: String = "#D71921",
    val ledHex: String = "#D71921",
    val keyCornerRadiusDp: Float = 7f,
    val keyBorderWidthDp: Float = 0.75f,
    val dotGridSpacingDp: Float = 14f,
    val dotGridAlpha: Float = 0.14f,
    val blurRadiusDp: Float = 45f,
    val glassAlpha: Float = 1f,
    val fontAsset: String = "DOTO",
)

@Immutable
data class MacroStep(
    val type: String,
    val value: String = "",
    val suffix: String = "",
    val count: Int = 1,
)

@Immutable
data class MacroDef(
    val id: String,
    val label: String,
    val steps: List<MacroStep>,
)

@Immutable
data class RegexExpander(
    val pattern: String,
    val replacement: String,
)

@Immutable
data class MacroMod(
    val id: String,
    val name: String,
    val author: String = "Local",
    val version: String = "1.0.0",
    val description: String = "",
    val macros: List<MacroDef> = emptyList(),
    val regexExpanders: List<RegexExpander> = emptyList(),
)

@Immutable
data class SoundPackMod(
    val id: String,
    val name: String,
    val author: String = "Local",
    val version: String = "1.0.0",
    val description: String = "",
    val mappings: Map<String, String> = emptyMap(),
)

@Immutable
data class ModManifest(
    val id: String,
    val name: String,
    val author: String,
    val version: String,
    val description: String,
    val category: ModCategory,
    val hasLayout: Boolean = false,
    val hasTheme: Boolean = false,
    val hasMacros: Boolean = false,
    val hasSounds: Boolean = false,
    val fontFile: String? = null,
)
