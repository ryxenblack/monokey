package dev.kbd01.ime.ui.companion

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.kbd01.ime.data.prefs.FontPreset
import dev.kbd01.ime.data.prefs.KbdPreferences
import dev.kbd01.ime.data.prefs.KbdSettings
import dev.kbd01.ime.mods.BuiltInMods
import dev.kbd01.ime.mods.LayoutKey
import dev.kbd01.ime.mods.LayoutMod
import dev.kbd01.ime.mods.LayoutRow
import dev.kbd01.ime.mods.MkeyPackager
import dev.kbd01.ime.mods.ModCategory
import dev.kbd01.ime.mods.ModManifest
import dev.kbd01.ime.mods.ModRepository
import dev.kbd01.ime.mods.ModValidator
import dev.kbd01.ime.mods.ThemeMod
import dev.kbd01.ime.ui.keyboard.KeyCap
import dev.kbd01.ime.ui.theme.DotMatrixBackground
import dev.kbd01.ime.ui.theme.DotoFontFamily
import dev.kbd01.ime.ui.theme.JetBrainsMonoFontFamily
import dev.kbd01.ime.ui.theme.KbdPalette
import dev.kbd01.ime.ui.theme.parseHexColor
import dev.kbd01.ime.ui.theme.toPalette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.io.File

private enum class StudioSubTab(val label: String) {
    SURFACE("SURFACE"),
    LAYOUT("LAYOUT"),
    EXPORT("EXPORT"),
}

private val COLOR_SWATCHES = listOf(
    "#000000", "#0A0A0A", "#141414", "#1B1713", "#262626",
    "#F4F4F0", "#FFFFFF", "#111111", "#D71921", "#FFB000",
    "#4285F4", "#D97757", "#7C9A82", "#00E5FF", "#A855F7",
)

@Composable
fun StudioTab(
    settings: KbdSettings,
    prefs: KbdPreferences,
    modRepository: ModRepository,
    palette: KbdPalette,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var activeSub by remember { mutableStateOf(StudioSubTab.SURFACE) }
    var sandboxText by remember { mutableStateOf("") }
    var statusMsg by remember { mutableStateOf("") }
    var showRawJson by remember { mutableStateOf(false) }

    // Draft Theme Mod state
    var bgHex by remember { mutableStateOf(BuiltInMods.defaultThemeMod.bgHex) }
    var keyBgHex by remember { mutableStateOf(BuiltInMods.defaultThemeMod.keyBgHex) }
    var keyPressedHex by remember { mutableStateOf(BuiltInMods.defaultThemeMod.keyPressedHex) }
    var keyBorderHex by remember { mutableStateOf(BuiltInMods.defaultThemeMod.keyBorderHex) }
    var textHex by remember { mutableStateOf(BuiltInMods.defaultThemeMod.textHex) }
    var accentHex by remember { mutableStateOf(BuiltInMods.defaultThemeMod.accentHex) }
    var ledHex by remember { mutableStateOf(BuiltInMods.defaultThemeMod.ledHex) }
    var cornerRadius by remember { mutableFloatStateOf(settings.keyCornerRadiusDp) }
    var borderWidth by remember { mutableFloatStateOf(1f) }
    var dotSpacing by remember { mutableFloatStateOf(14f) }
    var dotAlpha by remember { mutableFloatStateOf(0.14f) }
    var blurIntensity by remember { mutableFloatStateOf(settings.blurIntensity * 100f) }
    var glassAlpha by remember { mutableFloatStateOf(1f) }

    // Draft Layout Mod state
    var draftLayout by remember { mutableStateOf(BuiltInMods.qwertyLayout) }
    var selectedRowIdx by remember { mutableIntStateOf(0) }
    var selectedKeyIdx by remember { mutableIntStateOf(0) }

    // Meta & Export checkboxes
    var modName by remember { mutableStateOf("Custom Monokey") }
    var modAuthor by remember { mutableStateOf("Local") }
    var modVersion by remember { mutableStateOf("1.0.0") }
    var modDesc by remember { mutableStateOf("Built in Monokey Studio") }
    var bundleTheme by remember { mutableStateOf(true) }
    var bundleLayout by remember { mutableStateOf(true) }
    var bundleMacros by remember { mutableStateOf(false) }
    var importedFontFile by remember { mutableStateOf<File?>(null) }

    val draftTheme = remember(
        bgHex, keyBgHex, keyPressedHex, keyBorderHex, textHex, accentHex, ledHex,
        cornerRadius, borderWidth, dotSpacing, dotAlpha, blurIntensity, glassAlpha, modName, settings.fontPreset,
    ) {
        ThemeMod(
            id = modName.lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_').ifBlank { "custom_theme" },
            name = modName,
            author = modAuthor,
            version = modVersion,
            description = modDesc,
            bgHex = bgHex,
            keyBgHex = keyBgHex,
            keyPressedHex = keyPressedHex,
            keyBorderHex = keyBorderHex,
            textHex = textHex,
            accentHex = accentHex,
            ledHex = ledHex,
            keyCornerRadiusDp = cornerRadius,
            keyBorderWidthDp = borderWidth,
            dotGridSpacingDp = dotSpacing,
            dotGridAlpha = dotAlpha,
            blurRadiusDp = blurIntensity,
            glassAlpha = glassAlpha,
            fontAsset = settings.fontPreset.name,
        )
    }

    val previewPalette = remember(settings, draftTheme) {
        settings.copy(
            keyCornerRadiusDp = cornerRadius,
        ).toPalette(activeThemeMod = draftTheme)
    }

    val fontPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val res = modRepository.importFontFromUri(uri, "studio_font.ttf")
                res.onSuccess { f ->
                    importedFontFile = f
                    prefs.setCustomFontPath(f.absolutePath)
                    statusMsg = "FONT LOADED: ${f.name}"
                }.onFailure { err ->
                    statusMsg = "FONT ERR: ${err.message}"
                }
            }
        }
    }

    val exportMkeyLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/zip"),
    ) { uri ->
        if (uri != null) {
            scope.launch(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        MkeyPackager.exportPack(
                            out = out,
                            manifest = ModManifest(
                                id = draftTheme.id,
                                name = modName,
                                author = modAuthor,
                                version = modVersion,
                                description = modDesc,
                                category = ModCategory.PACK,
                            ),
                            layoutJson = if (bundleLayout) ModValidator.toJson(draftLayout) else null,
                            themeJson = if (bundleTheme) ModValidator.toJson(draftTheme) else null,
                            macrosJson = if (bundleMacros) ModValidator.toJson(BuiltInMods.defaultMacroMod) else null,
                            fontFile = importedFontFile,
                        )
                    }
                }.onSuccess { statusMsg = "EXPORTED .MKEY PACK" }
                    .onFailure { err -> statusMsg = "EXPORT ERR: ${err.message}" }
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            // --- PINNED TOP HALF: LIVE SANDBOX PREVIEW ---
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "STUDIO SANDBOX",
                    fontFamily = DotoFontFamily,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 18.sp,
                    letterSpacing = 1.6.sp,
                    color = palette.textPrimary,
                )
                if (statusMsg.isNotEmpty()) {
                    Text(
                        text = statusMsg,
                        fontFamily = DotoFontFamily,
                        fontSize = 9.sp,
                        color = palette.ledAccent,
                    )
                }
            }

            // Single-line test input box above live preview
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(34.dp)
                    .clip(RoundedCornerShape(7.dp))
                    .background(palette.surface)
                    .border(1.dp, palette.keyBorder, RoundedCornerShape(7.dp))
                    .padding(horizontal = 10.dp),
                contentAlignment = Alignment.CenterStart,
            ) {
                if (sandboxText.isEmpty()) {
                    Text(
                        text = "Tap preview keys to test or select a key in LAYOUT...",
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 11.sp,
                        color = palette.textMuted,
                    )
                }
                BasicTextField(
                    value = sandboxText,
                    onValueChange = { sandboxText = it },
                    singleLine = true,
                    textStyle = TextStyle(
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 12.sp,
                        color = palette.textPrimary,
                    ),
                    cursorBrush = SolidColor(previewPalette.ledAccent),
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            val previewShape = RoundedCornerShape(10.dp)
            DotMatrixBackground(
                palette = previewPalette,
                animateMesh = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(previewShape)
                    .border(1.dp, previewPalette.keyBorder, previewShape),
            ) {
                Column(modifier = Modifier.fillMaxWidth().padding(4.dp)) {
                    draftLayout.rows.forEachIndexed { rIdx, row ->
                        Row(modifier = Modifier.fillMaxWidth()) {
                            row.keys.forEachIndexed { kIdx, key ->
                                val isSelected = activeSub == StudioSubTab.LAYOUT && rIdx == selectedRowIdx && kIdx == selectedKeyIdx
                                KeyCap(
                                    label = key.label,
                                    subLabel = key.longPress.takeIf { it.isNotEmpty() },
                                    palette = previewPalette,
                                    height = 33.dp,
                                    fontSize = 11.sp,
                                    isFunctionKey = key.action != "NONE",
                                    isActive = isSelected,
                                    showLed = isSelected || key.action == "SHIFT",
                                    modifier = Modifier.weight(key.widthWeight),
                                    onPress = {
                                        if (activeSub == StudioSubTab.LAYOUT) {
                                            selectedRowIdx = rIdx
                                            selectedKeyIdx = kIdx
                                        } else {
                                            when (key.action) {
                                                "BACKSPACE" -> if (sandboxText.isNotEmpty()) sandboxText = sandboxText.dropLast(1)
                                                "SPACE" -> sandboxText += " "
                                                "ENTER" -> sandboxText = ""
                                                "NONE" -> sandboxText += key.output.ifEmpty { key.label }
                                            }
                                        }
                                    },
                                )
                            }
                        }
                    }
                }
            }

            // Sub-tab selector
            SegmentedSelectorRow(
                options = StudioSubTab.entries.map { it.label },
                selectedIndex = activeSub.ordinal,
                palette = palette,
                onSelect = { activeSub = StudioSubTab.entries[it] },
            )

            // --- SCROLLABLE BOTTOM HALF: VISUAL CONTROLS ---
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                when (activeSub) {
                    StudioSubTab.SURFACE -> {
                        SectionLabel("COLORS", palette)
                        ColorSwatchRow("BG", bgHex, palette) { bgHex = it }
                        ColorSwatchRow("KEY", keyBgHex, palette) { keyBgHex = it }
                        ColorSwatchRow("PRESS", keyPressedHex, palette) { keyPressedHex = it }
                        ColorSwatchRow("BORDER", keyBorderHex, palette) { keyBorderHex = it }
                        ColorSwatchRow("TEXT", textHex, palette) { textHex = it }
                        ColorSwatchRow("ACCENT", accentHex, palette) { accentHex = it }
                        ColorSwatchRow("LED", ledHex, palette) { ledHex = it }

                        SectionLabel("SURFACE GEOMETRY", palette)
                        StudioSlider("CORNER RADIUS · ${cornerRadius.toInt()}DP", cornerRadius, 0f..16f, palette) { cornerRadius = it }
                        StudioSlider("BORDER WIDTH · ${"%.1f".format(borderWidth)}DP", borderWidth, 0f..3f, palette) { borderWidth = it }
                        StudioSlider("DOT SPACING · ${dotSpacing.toInt()}DP", dotSpacing, 0f..28f, palette) { dotSpacing = it }
                        StudioSlider("DOT OPACITY · ${(dotAlpha * 100).toInt()}%", dotAlpha, 0f..0.6f, palette) { dotAlpha = it }
                        StudioSlider("BLUR INTENSITY · ${blurIntensity.toInt()}%", blurIntensity, 0f..100f, palette) { blurIntensity = it }
                        StudioSlider("GLASS ALPHA · ${(glassAlpha * 100).toInt()}%", glassAlpha, 0.15f..1f, palette) { glassAlpha = it }

                        SectionLabel("FONT", palette)
                        SegmentedSelectorRow(
                            options = listOf("DOTO", "JB MONO", "SYS MONO"),
                            selectedIndex = when (settings.fontPreset) {
                                FontPreset.DOTO -> 0
                                FontPreset.JETBRAINS_MONO -> 1
                                else -> 2
                            },
                            palette = palette,
                            onSelect = { idx ->
                                val preset = listOf(FontPreset.DOTO, FontPreset.JETBRAINS_MONO, FontPreset.SYSTEM_MONO)[idx]
                                scope.launch { prefs.setFontPreset(preset) }
                            },
                        )
                        HardwareButton(
                            label = "IMPORT LOCAL .TTF / .OTF FONT",
                            palette = palette,
                            primary = false,
                            modifier = Modifier.fillMaxWidth(),
                            onClick = { fontPicker.launch(arrayOf("*/*")) },
                        )
                    }

                    StudioSubTab.LAYOUT -> {
                        SectionLabel("BASE PRESET", palette)
                        SegmentedSelectorRow(
                            options = listOf("QWERTY", "COLEMAK-DH", "DEV COMPACT"),
                            selectedIndex = when (draftLayout.id) {
                                BuiltInMods.colemakDhLayout.id -> 1
                                BuiltInMods.devCompactLayout.id -> 2
                                else -> 0
                            },
                            palette = palette,
                            onSelect = { idx ->
                                draftLayout = listOf(
                                    BuiltInMods.qwertyLayout,
                                    BuiltInMods.colemakDhLayout,
                                    BuiltInMods.devCompactLayout,
                                )[idx]
                                selectedRowIdx = 0
                                selectedKeyIdx = 0
                            },
                        )

                        val safeRow = draftLayout.rows.getOrNull(selectedRowIdx)
                        val selKey = safeRow?.keys?.getOrNull(selectedKeyIdx)
                        if (selKey != null) {
                            SectionLabel("KEY EDITOR · ROW ${selectedRowIdx + 1} KEY ${selectedKeyIdx + 1}", palette)
                            HardwareCard(palette = palette) {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        StudioField("LABEL", selKey.label, palette, Modifier.weight(1f)) { v ->
                                            draftLayout = updateKeyAt(draftLayout, selectedRowIdx, selectedKeyIdx) { it.copy(label = v) }
                                        }
                                        StudioField("OUTPUT", selKey.output, palette, Modifier.weight(1f)) { v ->
                                            draftLayout = updateKeyAt(draftLayout, selectedRowIdx, selectedKeyIdx) { it.copy(output = v) }
                                        }
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        StudioField("LONG-PRESS", selKey.longPress, palette, Modifier.weight(1f)) { v ->
                                            draftLayout = updateKeyAt(draftLayout, selectedRowIdx, selectedKeyIdx) { it.copy(longPress = v) }
                                        }
                                        StudioField("ACTION / MACRO:ID", selKey.action, palette, Modifier.weight(1f)) { v ->
                                            draftLayout = updateKeyAt(draftLayout, selectedRowIdx, selectedKeyIdx) { it.copy(action = v.uppercase()) }
                                        }
                                    }
                                    StudioSlider("WIDTH WEIGHT · ${"%.1f".format(selKey.widthWeight)}X", selKey.widthWeight, 0.5f..5.0f, palette) { w ->
                                        draftLayout = updateKeyAt(draftLayout, selectedRowIdx, selectedKeyIdx) { it.copy(widthWeight = w) }
                                    }
                                }
                            }
                        }
                    }

                    StudioSubTab.EXPORT -> {
                        SectionLabel("MOD METADATA", palette)
                        HardwareCard(palette = palette) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                StudioField("MOD NAME", modName, palette, Modifier.fillMaxWidth()) { modName = it }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    StudioField("AUTHOR", modAuthor, palette, Modifier.weight(1f)) { modAuthor = it }
                                    StudioField("VERSION", modVersion, palette, Modifier.weight(0.6f)) { modVersion = it }
                                }
                                StudioField("DESCRIPTION", modDesc, palette, Modifier.fillMaxWidth()) { modDesc = it }
                            }
                        }

                        SectionLabel("BUNDLE CONTENTS", palette)
                        BundleCheck("THEME (theme.json)", bundleTheme, palette) { bundleTheme = it }
                        BundleCheck("LAYOUT (layout.json)", bundleLayout, palette) { bundleLayout = it }
                        BundleCheck("CORE MACROS (macros.json)", bundleMacros, palette) { bundleMacros = it }

                        HardwareButton(
                            label = "APPLY LOCALLY",
                            palette = palette,
                            primary = true,
                            modifier = Modifier.fillMaxWidth(),
                            onClick = {
                                scope.launch {
                                    val saved = modRepository.saveModFromStudio(
                                        manifest = ModManifest(
                                            id = draftTheme.id,
                                            name = modName,
                                            author = modAuthor,
                                            version = modVersion,
                                            description = modDesc,
                                            category = ModCategory.PACK,
                                        ),
                                        layout = if (bundleLayout) draftLayout else null,
                                        theme = if (bundleTheme) draftTheme else null,
                                        macros = if (bundleMacros) BuiltInMods.defaultMacroMod else null,
                                    )
                                    if (bundleTheme) prefs.setActiveThemeMod("${draftTheme.id}_theme")
                                    if (bundleLayout) prefs.setActiveLayoutMod("${draftTheme.id}_layout")
                                    if (bundleMacros) prefs.setActiveMacroMod("${draftTheme.id}_macros")
                                    statusMsg = "APPLIED: ${saved.name}"
                                }
                            },
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            HardwareButton(
                                label = "EXPORT .MKEY PACK",
                                palette = palette,
                                primary = false,
                                modifier = Modifier.weight(1f),
                                onClick = { exportMkeyLauncher.launch("${draftTheme.id}.mkey") },
                            )
                            HardwareButton(
                                label = "VIEW RAW JSON",
                                palette = palette,
                                primary = false,
                                modifier = Modifier.weight(1f),
                                onClick = { showRawJson = true },
                            )
                        }
                    }
                }
            }
        }

        if (showRawJson) {
            val raw = if (activeSub == StudioSubTab.LAYOUT) ModValidator.toJson(draftLayout) else ModValidator.toJson(draftTheme)
            JsonEditorOverlay(
                title = "GENERATED JSON",
                category = if (activeSub == StudioSubTab.LAYOUT) ModCategory.LAYOUT else ModCategory.THEME,
                initialJson = raw,
                palette = palette,
                onSave = null,
                onClose = { showRawJson = false },
            )
        }
    }
}

@Composable
private fun ColorSwatchRow(
    label: String,
    currentHex: String,
    palette: KbdPalette,
    onSelect: (String) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(text = label, fontFamily = DotoFontFamily, fontSize = 10.sp, color = palette.textSecondary)
            Text(text = currentHex, fontFamily = JetBrainsMonoFontFamily, fontSize = 10.sp, color = palette.textMuted)
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            COLOR_SWATCHES.take(10).forEach { hex ->
                val c = parseHexColor(hex, Color.Black)
                val selected = hex.equals(currentHex, ignoreCase = true)
                Box(
                    modifier = Modifier
                        .size(24.dp)
                        .clip(CircleShape)
                        .background(c)
                        .border(if (selected) 2.dp else 1.dp, if (selected) palette.ledAccent else palette.keyBorder, CircleShape)
                        .clickable { onSelect(hex) },
                )
            }
        }
    }
}

@Composable
private fun StudioSlider(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    palette: KbdPalette,
    onChange: (Float) -> Unit,
) {
    Column {
        Text(text = label, fontFamily = DotoFontFamily, fontSize = 9.sp, color = palette.textSecondary)
        Slider(
            value = value.coerceIn(range.start, range.endInclusive),
            onValueChange = onChange,
            valueRange = range,
            colors = SliderDefaults.colors(
                thumbColor = palette.ledAccent,
                activeTrackColor = palette.ledAccent,
                inactiveTrackColor = palette.keyBorder,
            ),
            modifier = Modifier.height(28.dp),
        )
    }
}

@Composable
private fun StudioField(
    label: String,
    value: String,
    palette: KbdPalette,
    modifier: Modifier,
    onValueChange: (String) -> Unit,
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(text = label, fontFamily = DotoFontFamily, fontSize = 8.sp, color = palette.textMuted)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(34.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(palette.background)
                .border(1.dp, palette.keyBorder, RoundedCornerShape(6.dp))
                .padding(horizontal = 8.dp),
            contentAlignment = Alignment.CenterStart,
        ) {
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = true,
                textStyle = TextStyle(fontFamily = JetBrainsMonoFontFamily, fontSize = 11.sp, color = palette.textPrimary),
                cursorBrush = SolidColor(palette.ledAccent),
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun BundleCheck(
    label: String,
    checked: Boolean,
    palette: KbdPalette,
    onChecked: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onChecked(!checked) }
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(
            checked = checked,
            onCheckedChange = onChecked,
            colors = CheckboxDefaults.colors(checkedColor = palette.ledAccent, uncheckedColor = palette.keyBorder),
        )
        Text(text = label, fontFamily = DotoFontFamily, fontSize = 10.sp, color = palette.textPrimary)
    }
}

private fun updateKeyAt(
    layout: LayoutMod,
    rowIdx: Int,
    keyIdx: Int,
    transform: (LayoutKey) -> LayoutKey,
): LayoutMod {
    val newRows = layout.rows.mapIndexed { r, row ->
        if (r != rowIdx) row
        else LayoutRow(row.keys.mapIndexed { k, key -> if (k != keyIdx) key else transform(key) })
    }
    return layout.copy(rows = newRows)
}
