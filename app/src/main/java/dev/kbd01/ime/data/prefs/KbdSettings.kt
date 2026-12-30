package dev.kbd01.ime.data.prefs

import androidx.compose.runtime.Immutable

enum class KbdThemeId(val label: String) {
    NOTHING_DARK("NOTHING DARK"),
    NOTHING_LIGHT("NOTHING LIGHT"),
    FIELD_AMBER("FIELD AMBER"),
    GLYPH_GLASS("GLYPH GLASS"),
}

enum class BlurAccent(val label: String, val argb: Long) {
    RED("RED", 0xFFD71921),
    PIXEL_BLUE("PIXEL BLUE", 0xFF4285F4),
    WARM_CLAY("WARM CLAY", 0xFFD97757),
    MINERAL_SAGE("MINERAL SAGE", 0xFF7C9A82),
    PURE_MONO("PURE MONO", 0xFFE6E6E6),
}

enum class DotGridDensity(val label: String, val stepDp: Float, val alpha: Float) {
    OFF("OFF", 0f, 0f),
    SUBTLE("SUBTLE", 14f, 0.14f),
    DENSE("DENSE", 9f, 0.24f),
}

enum class KeycapStyle(val label: String) {
    SCULPTED("SCULPTED"),
    OUTLINE("OUTLINE"),
    BORDERLESS("BORDERLESS"),
}

enum class KeyHeightPreset(val label: String, val rowHeightDp: Float) {
    COMPACT("COMPACT", 44f),
    STANDARD("STANDARD", 50f),
    TALL("TALL", 58f),
}

enum class OneHandedMode(val label: String) {
    OFF("OFF"),
    LEFT("LEFT"),
    RIGHT("RIGHT"),
}

enum class SoundProfile(val label: String) {
    THOCK("THOCK"),
    CLICK("CLICK"),
    TICK("TICK"),
    MUTE("MUTE"),
}

enum class FontPreset(val label: String) {
    DOTO("DOTO"),
    JETBRAINS_MONO("JETBRAINS MONO"),
    SYSTEM_MONO("SYSTEM MONO"),
    CUSTOM("CUSTOM FONT"),
}

enum class ToolbarStyle(val label: String) {
    ICON_AND_LABEL("ICON + LABEL"),
    ICON_ONLY("ICON ONLY"),
}

enum class HapticIntensity(val label: String, val strength: Float) {
    OFF("OFF", 0f),
    LOW("LOW", 0.35f),
    MEDIUM("MEDIUM", 0.68f),
    CRISP("CRISP", 1.0f),
}

enum class SpaceSwipeAction(val label: String) {
    CURSOR_SCRUB("CURSOR SCRUB"),
    SWITCH_LAYOUT("SWITCH LAYOUT"),
    SWITCH_MOD("SWITCH THEME"),
}

enum class SpaceSwipeUpAction(val label: String) {
    OPEN_CLIPBOARD("CLIPBOARD"),
    OPEN_TRACKPAD("TRACKPAD"),
    OPEN_MACROS("MACROS"),
    NONE("NONE"),
}

enum class BackspaceSwipeAction(val label: String) {
    WORD_DELETE_RESTORE("WORD DELETE"),
    CLEAR_LINE("CLEAR LINE"),
}

enum class ToolbarSlot(
    val label: String,
    val shortLabel: String,
    val tooltip: String,
) {
    UNDO("UNDO", "UNDO", "Undo Last Edit"),
    REDO("REDO", "REDO", "Redo Last Edit"),
    TRACKPAD("CURSOR", "CUR", "2D Cursor Trackpad & Selection"),
    CLIPBOARD("CLIPBOARD", "CLIP", "Clipboard Vault (Chunked Paste)"),
    SNIPPETS("SNIPPETS", "SNIP", "Snippets & Text Expanders"),
    SCRATCHPAD("SCRATCHPAD", "PAD", "Persistent Offline Scratchpad"),
    ONE_HANDED("ONE-HANDED", "1-H", "Toggle One-Handed Thumb Layout"),
    INCOGNITO("INCOGNITO", "INC", "Incognito — No Learning"),
    THEME_SWITCH("THEME", "THM", "Cycle Theme Preset"),
    MACROS("MACROS", "MOD", "Macros & Mod Actions"),
    CTRL("CTRL", "CTL", "Latch CTRL for Next Key (CTRL+A/C/V/Z/F)"),
}

val DEFAULT_TOOLBAR_SLOTS: List<ToolbarSlot> = listOf(
    ToolbarSlot.TRACKPAD,
    ToolbarSlot.CLIPBOARD,
    ToolbarSlot.SNIPPETS,
    ToolbarSlot.UNDO,
    ToolbarSlot.REDO,
)

@Immutable
data class KbdSettings(
    val themeId: KbdThemeId = KbdThemeId.NOTHING_DARK,
    val blurAccent: BlurAccent = BlurAccent.RED,
    val blurIntensity: Float = 0.45f,
    val dotGridDensity: DotGridDensity = DotGridDensity.SUBTLE,
    val keycapStyle: KeycapStyle = KeycapStyle.SCULPTED,
    val keyHeight: KeyHeightPreset = KeyHeightPreset.STANDARD,
    val oneHandedMode: OneHandedMode = OneHandedMode.OFF,
    val soundProfile: SoundProfile = SoundProfile.THOCK,
    val hapticStrength: Float = 0.68f,
    val hapticIntensity: HapticIntensity = HapticIntensity.MEDIUM,
    val autocorrectEnabled: Boolean = true,
    val autoCapEnabled: Boolean = true,
    val doubleSpacePeriodEnabled: Boolean = true,
    val inlineCalcEnabled: Boolean = true,
    val numberRowEnabled: Boolean = false,
    val incognitoEnabled: Boolean = false,
    val ephemeralClipboardEnabled: Boolean = false,
    val swipeBackspaceEnabled: Boolean = true,
    val showLongPressHints: Boolean = true,
    val keyPopupPreviewEnabled: Boolean = true,
    val toolbarStyle: ToolbarStyle = ToolbarStyle.ICON_AND_LABEL,

    // Swipe-Gesture Bindings
    val spaceSwipeLeftAction: SpaceSwipeAction = SpaceSwipeAction.CURSOR_SCRUB,
    val spaceSwipeRightAction: SpaceSwipeAction = SpaceSwipeAction.CURSOR_SCRUB,
    val spaceSwipeUpAction: SpaceSwipeUpAction = SpaceSwipeUpAction.OPEN_TRACKPAD,
    val backspaceSwipeAction: BackspaceSwipeAction = BackspaceSwipeAction.WORD_DELETE_RESTORE,

    // Geometry Tuning
    val keyHeightDp: Float = 50f,
    val horizontalKeyGapDp: Float = 4f,
    val verticalRowGapDp: Float = 6f,
    val keyCornerRadiusDp: Float = 7f,
    val bottomChinPaddingDp: Float = 4f,
    val keyLegendScale: Float = 1.0f,

    // Behavior Tuning
    val longPressDelayMs: Int = 320,
    val backspaceRepeatMs: Int = 55,
    val trackpadSensitivity: Float = 1.0f,
    val spaceScrubSensitivity: Float = 1.0f,
    val swipeBackspaceThresholdDp: Float = 26f,

    // Customizable Toolbar (5 active ordered slots)
    val toolbarSlots: List<ToolbarSlot> = DEFAULT_TOOLBAR_SLOTS,

    // Font & Active Mod IDs (offline .mkey engine)
    val fontPreset: FontPreset = FontPreset.DOTO,
    val customFontPath: String = "",
    val activeLayoutModId: String = "builtin_qwerty",
    val activeThemeModId: String = "",
    val activeSoundModId: String = "",
    val activeMacroModId: String = "",
    val hasCompletedOnboarding: Boolean = false,
)
