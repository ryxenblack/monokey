package dev.kbd01.ime.ui.companion

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.kbd01.ime.data.db.KbdDatabase
import dev.kbd01.ime.data.prefs.BackspaceSwipeAction
import dev.kbd01.ime.data.prefs.BlurAccent
import dev.kbd01.ime.data.prefs.DotGridDensity
import dev.kbd01.ime.data.prefs.HapticIntensity
import dev.kbd01.ime.data.prefs.KbdPreferences
import dev.kbd01.ime.data.prefs.KbdSettings
import dev.kbd01.ime.data.prefs.KbdThemeId
import dev.kbd01.ime.data.prefs.KeycapStyle
import dev.kbd01.ime.data.prefs.OneHandedMode
import dev.kbd01.ime.data.prefs.SoundProfile
import dev.kbd01.ime.data.prefs.SpaceSwipeAction
import dev.kbd01.ime.data.prefs.SpaceSwipeUpAction
import dev.kbd01.ime.data.prefs.ToolbarSlot
import dev.kbd01.ime.data.prefs.ToolbarStyle
import dev.kbd01.ime.feedback.HapticsController
import dev.kbd01.ime.feedback.SoundSynth
import dev.kbd01.ime.ui.theme.DotoFontFamily
import dev.kbd01.ime.ui.theme.JetBrainsMonoFontFamily
import dev.kbd01.ime.ui.theme.KbdPalette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TuningTab(
    settings: KbdSettings,
    prefs: KbdPreferences,
    db: KbdDatabase,
    soundSynth: SoundSynth,
    haptics: HapticsController,
    palette: KbdPalette,
    onReplaySetup: () -> Unit = {},
) {
    val scope = rememberCoroutineScope()
    val unigrams by db.userNgramDao().observeTopUnigrams(40).collectAsState(initial = emptyList())

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text(
            text = "TUNING",
            fontFamily = DotoFontFamily,
            fontWeight = FontWeight.ExtraBold,
            fontSize = 24.sp,
            letterSpacing = 2.sp,
            color = palette.textPrimary,
        )

        // Built-in Themes & Quick Surface Controls
        SectionLabel("THEME", palette)
        SegmentedSelectorRow(
            options = listOf("DARK", "LIGHT", "AMBER", "GLASS"),
            selectedIndex = settings.themeId.ordinal,
            palette = palette,
            onSelect = { idx -> scope.launch { prefs.setTheme(KbdThemeId.entries[idx]) } },
        )
        SegmentedSelectorRow(
            options = BlurAccent.entries.map { it.label.take(4) },
            selectedIndex = settings.blurAccent.ordinal,
            palette = palette,
            onSelect = { idx -> scope.launch { prefs.setBlurAccent(BlurAccent.entries[idx]) } },
        )
        SegmentedSelectorRow(
            options = KeycapStyle.entries.map { it.label },
            selectedIndex = settings.keycapStyle.ordinal,
            palette = palette,
            onSelect = { idx -> scope.launch { prefs.setKeycapStyle(KeycapStyle.entries[idx]) } },
        )
        SegmentedSelectorRow(
            options = DotGridDensity.entries.map { it.label },
            selectedIndex = settings.dotGridDensity.ordinal,
            palette = palette,
            onSelect = { idx -> scope.launch { prefs.setDotGridDensity(DotGridDensity.entries[idx]) } },
        )

        // One-Handed & Audio/Haptics
        SectionLabel("ONE-HANDED MODE", palette)
        SegmentedSelectorRow(
            options = OneHandedMode.entries.map { it.label },
            selectedIndex = settings.oneHandedMode.ordinal,
            palette = palette,
            onSelect = { idx -> scope.launch { prefs.setOneHandedMode(OneHandedMode.entries[idx]) } },
        )

        SectionLabel("SOUND SYNTH", palette)
        SegmentedSelectorRow(
            options = SoundProfile.entries.map { it.label },
            selectedIndex = settings.soundProfile.ordinal,
            palette = palette,
            onSelect = { idx ->
                val p = SoundProfile.entries[idx]
                soundSynth.play(p, isSpecialKey = false)
                scope.launch { prefs.setSoundProfile(p) }
            },
        )

        SectionLabel("HAPTIC INTENSITY", palette)
        SegmentedSelectorRow(
            options = HapticIntensity.entries.map { it.label },
            selectedIndex = settings.hapticIntensity.ordinal,
            palette = palette,
            onSelect = { idx ->
                val hi = HapticIntensity.entries[idx]
                haptics.keyTap(hi.strength, isSpecialKey = true)
                scope.launch { prefs.setHapticIntensity(hi) }
            },
        )

        SectionLabel("TYPING & TOOLBAR OPTIONS", palette)
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            HardwareToggleTile("AUTO-CAPITALIZE", settings.autoCapEnabled, palette, Modifier.weight(1f)) {
                scope.launch { prefs.setAutoCap(!settings.autoCapEnabled) }
            }
            HardwareToggleTile("DOUBLE-SPACE .", settings.doubleSpacePeriodEnabled, palette, Modifier.weight(1f)) {
                scope.launch { prefs.setDoubleSpacePeriod(!settings.doubleSpacePeriodEnabled) }
            }
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            HardwareToggleTile("LONG-PRESS HINTS", settings.showLongPressHints, palette, Modifier.weight(1f)) {
                scope.launch { prefs.setShowLongPressHints(!settings.showLongPressHints) }
            }
            HardwareToggleTile("KEY POPUP PREVIEW", settings.keyPopupPreviewEnabled, palette, Modifier.weight(1f)) {
                scope.launch { prefs.setKeyPopupPreview(!settings.keyPopupPreviewEnabled) }
            }
        }
        SegmentedSelectorRow(
            options = ToolbarStyle.entries.map { it.label },
            selectedIndex = settings.toolbarStyle.ordinal,
            palette = palette,
            onSelect = { idx -> scope.launch { prefs.setToolbarStyle(ToolbarStyle.entries[idx]) } },
        )

        SectionLabel("SWIPE-GESTURE BINDINGS", palette)
        HardwareCard(palette = palette) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("SPACEBAR SWIPE LEFT", fontFamily = DotoFontFamily, fontSize = 9.sp, color = palette.textMuted)
                SegmentedSelectorRow(
                    options = listOf("SCRUB", "LAYOUT", "THEME"),
                    selectedIndex = settings.spaceSwipeLeftAction.ordinal,
                    palette = palette,
                    onSelect = { idx -> scope.launch { prefs.setSpaceSwipeLeft(SpaceSwipeAction.entries[idx]) } },
                )
                Text("SPACEBAR SWIPE RIGHT", fontFamily = DotoFontFamily, fontSize = 9.sp, color = palette.textMuted)
                SegmentedSelectorRow(
                    options = listOf("SCRUB", "LAYOUT", "THEME"),
                    selectedIndex = settings.spaceSwipeRightAction.ordinal,
                    palette = palette,
                    onSelect = { idx -> scope.launch { prefs.setSpaceSwipeRight(SpaceSwipeAction.entries[idx]) } },
                )
                Text("SPACEBAR SWIPE UP", fontFamily = DotoFontFamily, fontSize = 9.sp, color = palette.textMuted)
                SegmentedSelectorRow(
                    options = listOf("CLIP", "CUR", "MOD", "OFF"),
                    selectedIndex = settings.spaceSwipeUpAction.ordinal,
                    palette = palette,
                    onSelect = { idx -> scope.launch { prefs.setSpaceSwipeUp(SpaceSwipeUpAction.entries[idx]) } },
                )
                Text("BACKSPACE SWIPE LEFT", fontFamily = DotoFontFamily, fontSize = 9.sp, color = palette.textMuted)
                SegmentedSelectorRow(
                    options = listOf("WORD DELETE", "CLEAR LINE"),
                    selectedIndex = settings.backspaceSwipeAction.ordinal,
                    palette = palette,
                    onSelect = { idx -> scope.launch { prefs.setBackspaceSwipeAction(BackspaceSwipeAction.entries[idx]) } },
                )
            }
        }

        // GEOMETRY SLIDERS
        SectionLabel("GEOMETRY", palette)
        HardwareCard(palette = palette) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                TuningSlider("KEY HEIGHT · ${settings.keyHeightDp.toInt()}DP", settings.keyHeightDp, 42f..64f, palette) { v ->
                    scope.launch { prefs.setKeyHeightDp(v) }
                }
                TuningSlider("HORIZONTAL KEY GAP · ${"%.1f".format(settings.horizontalKeyGapDp)}DP", settings.horizontalKeyGapDp, 2f..8f, palette) { v ->
                    scope.launch { prefs.setHorizontalKeyGapDp(v) }
                }
                TuningSlider("VERTICAL ROW GAP · ${"%.1f".format(settings.verticalRowGapDp)}DP", settings.verticalRowGapDp, 4f..12f, palette) { v ->
                    scope.launch { prefs.setVerticalRowGapDp(v) }
                }
                TuningSlider("KEY CORNER RADIUS · ${settings.keyCornerRadiusDp.toInt()}DP", settings.keyCornerRadiusDp, 0f..16f, palette) { v ->
                    scope.launch { prefs.setKeyCornerRadiusDp(v) }
                }
                TuningSlider("BOTTOM CHIN PADDING · ${settings.bottomChinPaddingDp.toInt()}DP", settings.bottomChinPaddingDp, 0f..32f, palette) { v ->
                    scope.launch { prefs.setBottomChinPaddingDp(v) }
                }
                TuningSlider("KEY LEGEND SCALE · ${"%.2f".format(settings.keyLegendScale)}X", settings.keyLegendScale, 0.8f..1.4f, palette) { v ->
                    scope.launch { prefs.setKeyLegendScale(v) }
                }
            }
        }

        // BEHAVIOR TUNING
        SectionLabel("BEHAVIOR", palette)
        HardwareCard(palette = palette) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                TuningSlider("LONG-PRESS DELAY · ${settings.longPressDelayMs}MS", settings.longPressDelayMs.toFloat(), 150f..500f, palette) { v ->
                    scope.launch { prefs.setLongPressDelayMs(v.toInt()) }
                }
                TuningSlider("BACKSPACE REPEAT · ${settings.backspaceRepeatMs}MS", settings.backspaceRepeatMs.toFloat(), 25f..100f, palette) { v ->
                    scope.launch { prefs.setBackspaceRepeatMs(v.toInt()) }
                }
                TuningSlider("TRACKPAD SENSITIVITY · ${"%.2f".format(settings.trackpadSensitivity)}X", settings.trackpadSensitivity, 0.5f..2.0f, palette) { v ->
                    scope.launch { prefs.setTrackpadSensitivity(v) }
                }
                TuningSlider("SPACE SCRUB SENSITIVITY · ${"%.2f".format(settings.spaceScrubSensitivity)}X", settings.spaceScrubSensitivity, 0.5f..2.0f, palette) { v ->
                    scope.launch { prefs.setSpaceScrubSensitivity(v) }
                }
                TuningSlider("SWIPE-BACKSPACE THRESHOLD · ${settings.swipeBackspaceThresholdDp.toInt()}DP", settings.swipeBackspaceThresholdDp, 16f..52f, palette) { v ->
                    scope.launch { prefs.setSwipeBackspaceThresholdDp(v) }
                }
            }
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            HardwareToggleTile("SWIPE-BACKSPACE", settings.swipeBackspaceEnabled, palette, Modifier.weight(1f)) {
                scope.launch { prefs.setSwipeBackspace(!settings.swipeBackspaceEnabled) }
            }
            HardwareToggleTile("EPHEMERAL 60S CLIP", settings.ephemeralClipboardEnabled, palette, Modifier.weight(1f)) {
                scope.launch { prefs.setEphemeralClipboard(!settings.ephemeralClipboardEnabled) }
            }
        }

        // CUSTOMIZABLE TOOLBAR SLOTS (5 active ordered slots)
        SectionLabel("TOOLBAR SLOTS (${settings.toolbarSlots.size}/5)", palette)
        HardwareCard(palette = palette) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "ACTIVE ORDER (TAP TO REMOVE / SHIFT)",
                    fontFamily = DotoFontFamily,
                    fontSize = 9.sp,
                    color = palette.textMuted,
                )
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    settings.toolbarSlots.forEachIndexed { idx, slot ->
                        val shape = RoundedCornerShape(5.dp)
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(shape)
                                .background(palette.ledAccent.copy(alpha = 0.16f))
                                .border(1.dp, palette.ledAccent, shape)
                                .clickable {
                                    // Cycle left or remove when tapping active slot
                                    val list = settings.toolbarSlots.toMutableList()
                                    if (list.size > 1 && idx == list.lastIndex) {
                                        list.removeAt(idx)
                                    } else if (idx > 0) {
                                        val tmp = list[idx - 1]
                                        list[idx - 1] = slot
                                        list[idx] = tmp
                                    }
                                    scope.launch { prefs.setToolbarSlots(list) }
                                }
                                .padding(vertical = 7.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = slot.shortLabel,
                                fontFamily = DotoFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 9.sp,
                                color = palette.ledAccent,
                            )
                        }
                    }
                }
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    ToolbarSlot.entries.forEach { slot ->
                        val enabled = slot in settings.toolbarSlots
                        val shape = RoundedCornerShape(5.dp)
                        Box(
                            modifier = Modifier
                                .clip(shape)
                                .background(if (enabled) palette.surfaceAlt else palette.background)
                                .border(1.dp, if (enabled) palette.ledAccent else palette.keyBorder, shape)
                                .clickable {
                                    val list = settings.toolbarSlots.toMutableList()
                                    if (enabled && list.size > 1) {
                                        list.remove(slot)
                                    } else if (!enabled && list.size < 5) {
                                        list.add(slot)
                                    } else if (!enabled) {
                                        list[list.lastIndex] = slot
                                    }
                                    scope.launch { prefs.setToolbarSlots(list) }
                                }
                                .padding(horizontal = 9.dp, vertical = 6.dp),
                        ) {
                            Text(
                                text = slot.label,
                                fontFamily = DotoFontFamily,
                                fontSize = 9.sp,
                                color = if (enabled) palette.ledAccent else palette.textSecondary,
                            )
                        }
                    }
                }
            }
        }

        SectionLabel("SETUP & ONBOARDING", palette)
        HardwareButton(
            label = "REPLAY SETUP GUIDE",
            palette = palette,
            primary = false,
            modifier = Modifier.fillMaxWidth(),
            onClick = onReplaySetup,
        )

        // Personal Dictionary Viewer/Clearer
        SectionLabel("PERSONAL DICTIONARY · ${unigrams.size} SHOWN", palette)
        HardwareCard(palette = palette) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(text = "STORED LOCALLY ONLY", fontFamily = DotoFontFamily, fontSize = 10.sp, color = palette.textMuted)
                    HardwareButton("CLEAR ALL", palette = palette, primary = false) {
                        scope.launch(Dispatchers.IO) {
                            db.userNgramDao().clearUnigrams()
                            db.userNgramDao().clearBigrams()
                        }
                    }
                }

                if (unigrams.isEmpty()) {
                    Text(text = "No learned words yet.", fontFamily = JetBrainsMonoFontFamily, fontSize = 12.sp, color = palette.textMuted)
                } else {
                    unigrams.take(20).forEach { entry ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(text = entry.word, fontFamily = JetBrainsMonoFontFamily, fontSize = 12.sp, color = palette.textPrimary, modifier = Modifier.weight(1f))
                            Text(text = "×${entry.count}", fontFamily = DotoFontFamily, fontSize = 10.sp, color = palette.textMuted, modifier = Modifier.padding(end = 10.dp))
                            Text(
                                text = "DEL",
                                fontFamily = DotoFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 9.sp,
                                color = palette.ledAccent,
                                modifier = Modifier
                                    .clickable { scope.launch(Dispatchers.IO) { db.userNgramDao().deleteUnigram(entry.word) } }
                                    .padding(horizontal = 6.dp, vertical = 4.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TuningSlider(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    palette: KbdPalette,
    onFinished: (() -> Unit)? = null,
    onChange: (Float) -> Unit,
) {
    Column {
        Text(text = label, fontFamily = DotoFontFamily, fontSize = 9.sp, color = palette.textSecondary)
        Slider(
            value = value.coerceIn(range.start, range.endInclusive),
            onValueChange = onChange,
            onValueChangeFinished = onFinished,
            valueRange = range,
            colors = SliderDefaults.colors(
                thumbColor = palette.ledAccent,
                activeTrackColor = palette.ledAccent,
                inactiveTrackColor = palette.keyBorder,
            ),
            modifier = Modifier.height(30.dp),
        )
    }
}
