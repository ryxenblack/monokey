package dev.kbd01.ime.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.kbdDataStore: DataStore<Preferences> by preferencesDataStore(name = "kbd01_prefs")

class KbdPreferences(private val context: Context) {
    private object Keys {
        val THEME_ID = stringPreferencesKey("theme_id")
        val BLUR_ACCENT = stringPreferencesKey("blur_accent")
        val BLUR_INTENSITY = floatPreferencesKey("blur_intensity")
        val DOT_GRID_DENSITY = stringPreferencesKey("dot_grid_density")
        val KEYCAP_STYLE = stringPreferencesKey("keycap_style")
        val KEY_HEIGHT = stringPreferencesKey("key_height")
        val ONE_HANDED_MODE = stringPreferencesKey("one_handed_mode")
        val SOUND_PROFILE = stringPreferencesKey("sound_profile")
        val HAPTIC_STRENGTH = floatPreferencesKey("haptic_strength")
        val HAPTIC_INTENSITY = stringPreferencesKey("haptic_intensity")
        val AUTOCORRECT = booleanPreferencesKey("autocorrect")
        val AUTO_CAP = booleanPreferencesKey("auto_cap")
        val DOUBLE_SPACE_PERIOD = booleanPreferencesKey("double_space_period")
        val INLINE_CALC = booleanPreferencesKey("inline_calc")
        val NUMBER_ROW = booleanPreferencesKey("number_row")
        val INCOGNITO = booleanPreferencesKey("incognito")
        val EPHEMERAL_CLIPBOARD = booleanPreferencesKey("ephemeral_clipboard")
        val SWIPE_BACKSPACE = booleanPreferencesKey("swipe_backspace")
        val SHOW_LONG_PRESS_HINTS = booleanPreferencesKey("show_long_press_hints")
        val KEY_POPUP_PREVIEW = booleanPreferencesKey("key_popup_preview")
        val TOOLBAR_STYLE = stringPreferencesKey("toolbar_style")

        // Swipe-Gesture Bindings
        val SPACE_SWIPE_LEFT = stringPreferencesKey("space_swipe_left")
        val SPACE_SWIPE_RIGHT = stringPreferencesKey("space_swipe_right")
        val SPACE_SWIPE_UP = stringPreferencesKey("space_swipe_up")
        val BS_SWIPE_ACTION = stringPreferencesKey("bs_swipe_action")

        // Geometry
        val KEY_HEIGHT_DP = floatPreferencesKey("key_height_dp")
        val H_KEY_GAP_DP = floatPreferencesKey("h_key_gap_dp")
        val V_ROW_GAP_DP = floatPreferencesKey("v_row_gap_dp")
        val KEY_CORNER_RADIUS_DP = floatPreferencesKey("key_corner_radius_dp")
        val BOTTOM_CHIN_DP = floatPreferencesKey("bottom_chin_dp")
        val KEY_LEGEND_SCALE = floatPreferencesKey("key_legend_scale")

        // Behavior
        val LONG_PRESS_DELAY_MS = intPreferencesKey("long_press_delay_ms")
        val BS_REPEAT_MS = intPreferencesKey("bs_repeat_ms")
        val TRACKPAD_SENS = floatPreferencesKey("trackpad_sens")
        val SPACE_SCRUB_SENS = floatPreferencesKey("space_scrub_sens")
        val SWIPE_BS_THRESHOLD_DP = floatPreferencesKey("swipe_bs_threshold_dp")

        // Toolbar & Mods
        val TOOLBAR_SLOTS = stringPreferencesKey("toolbar_slots")
        val FONT_PRESET = stringPreferencesKey("font_preset")
        val CUSTOM_FONT_PATH = stringPreferencesKey("custom_font_path")
        val ACTIVE_LAYOUT_MOD = stringPreferencesKey("active_layout_mod")
        val ACTIVE_THEME_MOD = stringPreferencesKey("active_theme_mod")
        val ACTIVE_SOUND_MOD = stringPreferencesKey("active_sound_mod")
        val ACTIVE_MACRO_MOD = stringPreferencesKey("active_macro_mod")
        val HAS_COMPLETED_ONBOARDING = booleanPreferencesKey("has_completed_onboarding")
    }

    val settings: Flow<KbdSettings> = context.kbdDataStore.data.map { prefs ->
        val presetHeight = enumOrDefault(prefs[Keys.KEY_HEIGHT], KeyHeightPreset.STANDARD)
        val parsedSlots = prefs[Keys.TOOLBAR_SLOTS]
            ?.split(",")
            ?.mapNotNull { raw -> runCatching { ToolbarSlot.valueOf(raw.trim()) }.getOrNull() }
            ?.distinct()
            ?.take(5)
            ?.takeIf { it.isNotEmpty() }
            ?: DEFAULT_TOOLBAR_SLOTS
        val intensity = enumOrDefault(prefs[Keys.HAPTIC_INTENSITY], HapticIntensity.MEDIUM)

        KbdSettings(
            themeId = enumOrDefault(prefs[Keys.THEME_ID], KbdThemeId.NOTHING_DARK),
            blurAccent = enumOrDefault(prefs[Keys.BLUR_ACCENT], BlurAccent.RED),
            blurIntensity = (prefs[Keys.BLUR_INTENSITY] ?: 0.45f).coerceIn(0f, 1f),
            dotGridDensity = enumOrDefault(prefs[Keys.DOT_GRID_DENSITY], DotGridDensity.SUBTLE),
            keycapStyle = enumOrDefault(prefs[Keys.KEYCAP_STYLE], KeycapStyle.SCULPTED),
            keyHeight = presetHeight,
            oneHandedMode = enumOrDefault(prefs[Keys.ONE_HANDED_MODE], OneHandedMode.OFF),
            soundProfile = enumOrDefault(prefs[Keys.SOUND_PROFILE], SoundProfile.THOCK),
            hapticStrength = (prefs[Keys.HAPTIC_STRENGTH] ?: intensity.strength).coerceIn(0f, 1f),
            hapticIntensity = intensity,
            autocorrectEnabled = prefs[Keys.AUTOCORRECT] ?: true,
            autoCapEnabled = prefs[Keys.AUTO_CAP] ?: true,
            doubleSpacePeriodEnabled = prefs[Keys.DOUBLE_SPACE_PERIOD] ?: true,
            inlineCalcEnabled = prefs[Keys.INLINE_CALC] ?: true,
            numberRowEnabled = prefs[Keys.NUMBER_ROW] ?: false,
            incognitoEnabled = prefs[Keys.INCOGNITO] ?: false,
            ephemeralClipboardEnabled = prefs[Keys.EPHEMERAL_CLIPBOARD] ?: false,
            swipeBackspaceEnabled = prefs[Keys.SWIPE_BACKSPACE] ?: true,
            showLongPressHints = prefs[Keys.SHOW_LONG_PRESS_HINTS] ?: true,
            keyPopupPreviewEnabled = prefs[Keys.KEY_POPUP_PREVIEW] ?: true,
            toolbarStyle = enumOrDefault(prefs[Keys.TOOLBAR_STYLE], ToolbarStyle.ICON_AND_LABEL),
            spaceSwipeLeftAction = enumOrDefault(prefs[Keys.SPACE_SWIPE_LEFT], SpaceSwipeAction.CURSOR_SCRUB),
            spaceSwipeRightAction = enumOrDefault(prefs[Keys.SPACE_SWIPE_RIGHT], SpaceSwipeAction.CURSOR_SCRUB),
            spaceSwipeUpAction = enumOrDefault(prefs[Keys.SPACE_SWIPE_UP], SpaceSwipeUpAction.OPEN_TRACKPAD),
            backspaceSwipeAction = enumOrDefault(prefs[Keys.BS_SWIPE_ACTION], BackspaceSwipeAction.WORD_DELETE_RESTORE),
            keyHeightDp = (prefs[Keys.KEY_HEIGHT_DP] ?: presetHeight.rowHeightDp).coerceIn(42f, 64f),
            horizontalKeyGapDp = (prefs[Keys.H_KEY_GAP_DP] ?: 4f).coerceIn(2f, 8f),
            verticalRowGapDp = (prefs[Keys.V_ROW_GAP_DP] ?: 6f).coerceIn(4f, 12f),
            keyCornerRadiusDp = (prefs[Keys.KEY_CORNER_RADIUS_DP] ?: 7f).coerceIn(0f, 16f),
            bottomChinPaddingDp = (prefs[Keys.BOTTOM_CHIN_DP] ?: 4f).coerceIn(0f, 32f),
            keyLegendScale = (prefs[Keys.KEY_LEGEND_SCALE] ?: 1.0f).coerceIn(0.8f, 1.4f),
            longPressDelayMs = (prefs[Keys.LONG_PRESS_DELAY_MS] ?: 320).coerceIn(150, 500),
            backspaceRepeatMs = (prefs[Keys.BS_REPEAT_MS] ?: 55).coerceIn(25, 100),
            trackpadSensitivity = (prefs[Keys.TRACKPAD_SENS] ?: 1.0f).coerceIn(0.5f, 2.0f),
            spaceScrubSensitivity = (prefs[Keys.SPACE_SCRUB_SENS] ?: 1.0f).coerceIn(0.5f, 2.0f),
            swipeBackspaceThresholdDp = (prefs[Keys.SWIPE_BS_THRESHOLD_DP] ?: 26f).coerceIn(16f, 52f),
            toolbarSlots = parsedSlots,
            fontPreset = enumOrDefault(prefs[Keys.FONT_PRESET], FontPreset.DOTO),
            customFontPath = prefs[Keys.CUSTOM_FONT_PATH].orEmpty(),
            activeLayoutModId = prefs[Keys.ACTIVE_LAYOUT_MOD] ?: "builtin_qwerty",
            activeThemeModId = prefs[Keys.ACTIVE_THEME_MOD].orEmpty(),
            activeSoundModId = prefs[Keys.ACTIVE_SOUND_MOD].orEmpty(),
            activeMacroModId = prefs[Keys.ACTIVE_MACRO_MOD].orEmpty(),
            hasCompletedOnboarding = prefs[Keys.HAS_COMPLETED_ONBOARDING] ?: false,
        )
    }

    suspend fun setTheme(value: KbdThemeId) = context.kbdDataStore.edit {
        it[Keys.THEME_ID] = value.name
        it[Keys.ACTIVE_THEME_MOD] = ""
    }
    suspend fun setBlurAccent(value: BlurAccent) = context.kbdDataStore.edit { it[Keys.BLUR_ACCENT] = value.name }
    suspend fun setBlurIntensity(value: Float) = context.kbdDataStore.edit { it[Keys.BLUR_INTENSITY] = value.coerceIn(0f, 1f) }
    suspend fun setDotGridDensity(value: DotGridDensity) = context.kbdDataStore.edit { it[Keys.DOT_GRID_DENSITY] = value.name }
    suspend fun setKeycapStyle(value: KeycapStyle) = context.kbdDataStore.edit { it[Keys.KEYCAP_STYLE] = value.name }
    suspend fun setKeyHeight(value: KeyHeightPreset) = context.kbdDataStore.edit {
        it[Keys.KEY_HEIGHT] = value.name
        it[Keys.KEY_HEIGHT_DP] = value.rowHeightDp
    }
    suspend fun setOneHandedMode(value: OneHandedMode) = context.kbdDataStore.edit { it[Keys.ONE_HANDED_MODE] = value.name }
    suspend fun setSoundProfile(value: SoundProfile) = context.kbdDataStore.edit { it[Keys.SOUND_PROFILE] = value.name }
    suspend fun setHapticStrength(value: Float) = context.kbdDataStore.edit { it[Keys.HAPTIC_STRENGTH] = value.coerceIn(0f, 1f) }
    suspend fun setHapticIntensity(value: HapticIntensity) = context.kbdDataStore.edit {
        it[Keys.HAPTIC_INTENSITY] = value.name
        it[Keys.HAPTIC_STRENGTH] = value.strength
    }
    suspend fun setAutocorrect(enabled: Boolean) = context.kbdDataStore.edit { it[Keys.AUTOCORRECT] = enabled }
    suspend fun setAutoCap(enabled: Boolean) = context.kbdDataStore.edit { it[Keys.AUTO_CAP] = enabled }
    suspend fun setDoubleSpacePeriod(enabled: Boolean) = context.kbdDataStore.edit { it[Keys.DOUBLE_SPACE_PERIOD] = enabled }
    suspend fun setInlineCalc(enabled: Boolean) = context.kbdDataStore.edit { it[Keys.INLINE_CALC] = enabled }
    suspend fun setNumberRow(enabled: Boolean) = context.kbdDataStore.edit { it[Keys.NUMBER_ROW] = enabled }
    suspend fun setIncognito(enabled: Boolean) = context.kbdDataStore.edit { it[Keys.INCOGNITO] = enabled }
    suspend fun setEphemeralClipboard(enabled: Boolean) = context.kbdDataStore.edit { it[Keys.EPHEMERAL_CLIPBOARD] = enabled }
    suspend fun setSwipeBackspace(enabled: Boolean) = context.kbdDataStore.edit { it[Keys.SWIPE_BACKSPACE] = enabled }
    suspend fun setShowLongPressHints(enabled: Boolean) = context.kbdDataStore.edit { it[Keys.SHOW_LONG_PRESS_HINTS] = enabled }
    suspend fun setKeyPopupPreview(enabled: Boolean) = context.kbdDataStore.edit { it[Keys.KEY_POPUP_PREVIEW] = enabled }
    suspend fun setToolbarStyle(value: ToolbarStyle) = context.kbdDataStore.edit { it[Keys.TOOLBAR_STYLE] = value.name }

    // Swipe bindings
    suspend fun setSpaceSwipeLeft(value: SpaceSwipeAction) = context.kbdDataStore.edit { it[Keys.SPACE_SWIPE_LEFT] = value.name }
    suspend fun setSpaceSwipeRight(value: SpaceSwipeAction) = context.kbdDataStore.edit { it[Keys.SPACE_SWIPE_RIGHT] = value.name }
    suspend fun setSpaceSwipeUp(value: SpaceSwipeUpAction) = context.kbdDataStore.edit { it[Keys.SPACE_SWIPE_UP] = value.name }
    suspend fun setBackspaceSwipeAction(value: BackspaceSwipeAction) = context.kbdDataStore.edit { it[Keys.BS_SWIPE_ACTION] = value.name }

    // Geometry setters
    suspend fun setKeyHeightDp(dp: Float) = context.kbdDataStore.edit { it[Keys.KEY_HEIGHT_DP] = dp.coerceIn(42f, 64f) }
    suspend fun setHorizontalKeyGapDp(dp: Float) = context.kbdDataStore.edit { it[Keys.H_KEY_GAP_DP] = dp.coerceIn(2f, 8f) }
    suspend fun setVerticalRowGapDp(dp: Float) = context.kbdDataStore.edit { it[Keys.V_ROW_GAP_DP] = dp.coerceIn(4f, 12f) }
    suspend fun setKeyCornerRadiusDp(dp: Float) = context.kbdDataStore.edit { it[Keys.KEY_CORNER_RADIUS_DP] = dp.coerceIn(0f, 16f) }
    suspend fun setBottomChinPaddingDp(dp: Float) = context.kbdDataStore.edit { it[Keys.BOTTOM_CHIN_DP] = dp.coerceIn(0f, 32f) }
    suspend fun setKeyLegendScale(scale: Float) = context.kbdDataStore.edit { it[Keys.KEY_LEGEND_SCALE] = scale.coerceIn(0.8f, 1.4f) }

    // Behavior setters
    suspend fun setLongPressDelayMs(ms: Int) = context.kbdDataStore.edit { it[Keys.LONG_PRESS_DELAY_MS] = ms.coerceIn(150, 500) }
    suspend fun setBackspaceRepeatMs(ms: Int) = context.kbdDataStore.edit { it[Keys.BS_REPEAT_MS] = ms.coerceIn(25, 100) }
    suspend fun setTrackpadSensitivity(v: Float) = context.kbdDataStore.edit { it[Keys.TRACKPAD_SENS] = v.coerceIn(0.5f, 2.0f) }
    suspend fun setSpaceScrubSensitivity(v: Float) = context.kbdDataStore.edit { it[Keys.SPACE_SCRUB_SENS] = v.coerceIn(0.5f, 2.0f) }
    suspend fun setSwipeBackspaceThresholdDp(dp: Float) = context.kbdDataStore.edit { it[Keys.SWIPE_BS_THRESHOLD_DP] = dp.coerceIn(16f, 52f) }

    // Toolbar & Mods setters
    suspend fun setToolbarSlots(slots: List<ToolbarSlot>) = context.kbdDataStore.edit {
        val clean = slots.distinct().take(5).ifEmpty { DEFAULT_TOOLBAR_SLOTS }
        it[Keys.TOOLBAR_SLOTS] = clean.joinToString(",") { s -> s.name }
    }
    suspend fun setFontPreset(preset: FontPreset) = context.kbdDataStore.edit { it[Keys.FONT_PRESET] = preset.name }
    suspend fun setCustomFontPath(path: String) = context.kbdDataStore.edit {
        it[Keys.CUSTOM_FONT_PATH] = path
        if (path.isNotBlank()) it[Keys.FONT_PRESET] = FontPreset.CUSTOM.name
    }
    suspend fun setActiveLayoutMod(id: String) = context.kbdDataStore.edit { it[Keys.ACTIVE_LAYOUT_MOD] = id }
    suspend fun setActiveThemeMod(id: String) = context.kbdDataStore.edit { it[Keys.ACTIVE_THEME_MOD] = id }
    suspend fun setActiveSoundMod(id: String) = context.kbdDataStore.edit { it[Keys.ACTIVE_SOUND_MOD] = id }
    suspend fun setActiveMacroMod(id: String) = context.kbdDataStore.edit { it[Keys.ACTIVE_MACRO_MOD] = id }
    suspend fun setHasCompletedOnboarding(done: Boolean) = context.kbdDataStore.edit { it[Keys.HAS_COMPLETED_ONBOARDING] = done }

    /**
     * Applies a full profile snapshot restored from a portable `.mkey` backup.
     */
    suspend fun restoreSnapshot(map: Map<String, String>) = context.kbdDataStore.edit { prefs ->
        map["themeId"]?.let { prefs[Keys.THEME_ID] = it }
        map["blurAccent"]?.let { prefs[Keys.BLUR_ACCENT] = it }
        map["blurIntensity"]?.toFloatOrNull()?.let { prefs[Keys.BLUR_INTENSITY] = it.coerceIn(0f, 1f) }
        map["dotGridDensity"]?.let { prefs[Keys.DOT_GRID_DENSITY] = it }
        map["keycapStyle"]?.let { prefs[Keys.KEYCAP_STYLE] = it }
        map["keyHeightDp"]?.toFloatOrNull()?.let { prefs[Keys.KEY_HEIGHT_DP] = it.coerceIn(42f, 64f) }
        map["horizontalKeyGapDp"]?.toFloatOrNull()?.let { prefs[Keys.H_KEY_GAP_DP] = it.coerceIn(2f, 8f) }
        map["verticalRowGapDp"]?.toFloatOrNull()?.let { prefs[Keys.V_ROW_GAP_DP] = it.coerceIn(4f, 12f) }
        map["keyCornerRadiusDp"]?.toFloatOrNull()?.let { prefs[Keys.KEY_CORNER_RADIUS_DP] = it.coerceIn(0f, 16f) }
        map["bottomChinPaddingDp"]?.toFloatOrNull()?.let { prefs[Keys.BOTTOM_CHIN_DP] = it.coerceIn(0f, 32f) }
        map["keyLegendScale"]?.toFloatOrNull()?.let { prefs[Keys.KEY_LEGEND_SCALE] = it.coerceIn(0.8f, 1.4f) }
        map["toolbarSlots"]?.let { prefs[Keys.TOOLBAR_SLOTS] = it }
        map["toolbarStyle"]?.let { prefs[Keys.TOOLBAR_STYLE] = it }
        map["hapticIntensity"]?.let {
            prefs[Keys.HAPTIC_INTENSITY] = it
            runCatching { HapticIntensity.valueOf(it) }.getOrNull()?.let { hi -> prefs[Keys.HAPTIC_STRENGTH] = hi.strength }
        }
        map["soundProfile"]?.let { prefs[Keys.SOUND_PROFILE] = it }
        map["autoCapEnabled"]?.toBooleanStrictOrNull()?.let { prefs[Keys.AUTO_CAP] = it }
        map["doubleSpacePeriodEnabled"]?.toBooleanStrictOrNull()?.let { prefs[Keys.DOUBLE_SPACE_PERIOD] = it }
        map["showLongPressHints"]?.toBooleanStrictOrNull()?.let { prefs[Keys.SHOW_LONG_PRESS_HINTS] = it }
        map["keyPopupPreviewEnabled"]?.toBooleanStrictOrNull()?.let { prefs[Keys.KEY_POPUP_PREVIEW] = it }
        map["spaceSwipeLeftAction"]?.let { prefs[Keys.SPACE_SWIPE_LEFT] = it }
        map["spaceSwipeRightAction"]?.let { prefs[Keys.SPACE_SWIPE_RIGHT] = it }
        map["spaceSwipeUpAction"]?.let { prefs[Keys.SPACE_SWIPE_UP] = it }
        map["backspaceSwipeAction"]?.let { prefs[Keys.BS_SWIPE_ACTION] = it }
        map["activeLayoutModId"]?.let { prefs[Keys.ACTIVE_LAYOUT_MOD] = it }
        map["activeThemeModId"]?.let { prefs[Keys.ACTIVE_THEME_MOD] = it }
        map["activeMacroModId"]?.let { prefs[Keys.ACTIVE_MACRO_MOD] = it }
    }

    private inline fun <reified T : Enum<T>> enumOrDefault(raw: String?, fallback: T): T {
        if (raw == null) return fallback
        return runCatching { enumValueOf<T>(raw) }.getOrDefault(fallback)
    }
}
