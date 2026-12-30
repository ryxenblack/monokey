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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import dev.kbd01.ime.data.db.AppModRuleEntity
import dev.kbd01.ime.data.db.InstalledModEntity
import dev.kbd01.ime.data.db.KbdDatabase
import dev.kbd01.ime.data.prefs.KbdPreferences
import dev.kbd01.ime.data.prefs.KbdSettings
import dev.kbd01.ime.mods.BuiltInMods
import dev.kbd01.ime.mods.MkeyPackager
import dev.kbd01.ime.mods.ModCategory
import dev.kbd01.ime.mods.ModManifest
import dev.kbd01.ime.mods.ModRepository
import dev.kbd01.ime.mods.ProfileBackup
import dev.kbd01.ime.ui.theme.DotoFontFamily
import dev.kbd01.ime.ui.theme.JetBrainsMonoFontFamily
import dev.kbd01.ime.ui.theme.KbdPalette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun ModsTab(
    settings: KbdSettings,
    prefs: KbdPreferences,
    db: KbdDatabase,
    modRepository: ModRepository,
    palette: KbdPalette,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val allMods by db.modDao().observeAll().collectAsState(initial = emptyList())
    val appRules by db.appModRuleDao().observeAll().collectAsState(initial = emptyList())
    var rulePackage by remember { mutableStateOf("") }
    var ruleLayoutId by remember { mutableStateOf("builtin_terminal_mono") }
    var showRules by remember { mutableStateOf(false) }
    var filterCategory by remember { mutableStateOf(ModCategory.LAYOUT) }
    var statusMsg by remember { mutableStateOf("") }
    var editingMod by remember { mutableStateOf<InstalledModEntity?>(null) }
    var pendingExportMod by remember { mutableStateOf<InstalledModEntity?>(null) }

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val res = modRepository.importModFromUri(uri, uri.lastPathSegment)
                statusMsg = res.fold(
                    onSuccess = { list -> "IMPORTED ${list.size} MOD(S)" },
                    onFailure = { err -> "ERR: ${err.message ?: "INVALID FILE"}" },
                )
            }
        }
    }

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/zip"),
    ) { uri ->
        val mod = pendingExportMod
        pendingExportMod = null
        if (uri != null && mod != null) {
            scope.launch(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        val cat = runCatching { ModCategory.valueOf(mod.category) }.getOrDefault(ModCategory.PACK)
                        MkeyPackager.exportPack(
                            out = out,
                            manifest = ModManifest(
                                id = mod.id,
                                name = mod.name,
                                author = mod.author,
                                version = mod.version,
                                description = mod.description,
                                category = cat,
                            ),
                            layoutJson = if (cat == ModCategory.LAYOUT) mod.rawJson else null,
                            themeJson = if (cat == ModCategory.THEME) mod.rawJson else null,
                            macrosJson = if (cat == ModCategory.MACRO) mod.rawJson else null,
                        )
                    }
                }.onSuccess {
                    statusMsg = "EXPORTED ${mod.name}.mkey"
                }.onFailure { err ->
                    statusMsg = "EXPORT ERR: ${err.message}"
                }
            }
        }
    }

    val exportBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/zip"),
    ) { uri ->
        if (uri != null) {
            scope.launch(Dispatchers.IO) {
                runCatching {
                    val snippets = db.snippetDao().getAll()
                    val layoutJson = db.modDao().getById(settings.activeLayoutModId)?.rawJson
                    val themeJson = settings.activeThemeModId.takeIf { it.isNotBlank() }?.let { db.modDao().getById(it)?.rawJson }
                    val macrosJson = db.modDao().getById(settings.activeMacroModId.ifBlank { "builtin_macros" })?.rawJson
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        ProfileBackup.exportBackup(out, settings, snippets, layoutJson, themeJson, macrosJson)
                    }
                }.onSuccess {
                    statusMsg = "EXPORTED FULL BACKUP (.MKEY)"
                }.onFailure { err ->
                    statusMsg = "ERR: ${err.message}"
                }
            }
        }
    }

    val importBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            scope.launch(Dispatchers.IO) {
                runCatching {
                    val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                        ?: error("Cannot open backup")
                    val restored = ProfileBackup.importBackup(bytes.inputStream()).getOrThrow()
                    prefs.restoreSnapshot(restored.settingsMap)
                    restored.snippets.forEach { db.snippetDao().upsert(it) }
                    restored.layoutJson?.let { runCatching { modRepository.detectAndValidateSingleJson(it) }.getOrNull()?.let { m -> db.modDao().upsert(m) } }
                    restored.themeJson?.let { runCatching { modRepository.detectAndValidateSingleJson(it) }.getOrNull()?.let { m -> db.modDao().upsert(m) } }
                    restored.macrosJson?.let { runCatching { modRepository.detectAndValidateSingleJson(it) }.getOrNull()?.let { m -> db.modDao().upsert(m) } }
                }.onSuccess {
                    statusMsg = "BACKUP RESTORED"
                }.onFailure { err ->
                    statusMsg = "ERR: ${err.message}"
                }
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "MODS",
                    fontFamily = DotoFontFamily,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 24.sp,
                    letterSpacing = 2.sp,
                    color = palette.textPrimary,
                )
                HardwareButton(
                    label = "IMPORT .MKEY",
                    palette = palette,
                    primary = true,
                    onClick = {
                        importLauncher.launch(arrayOf("application/json", "application/zip", "application/octet-stream", "*/*"))
                    },
                )
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                HardwareButton("EXPORT FULL BACKUP", palette, primary = false, modifier = Modifier.weight(1f)) {
                    exportBackupLauncher.launch("monokey_backup.mkey")
                }
                HardwareButton("IMPORT BACKUP", palette, primary = false, modifier = Modifier.weight(1f)) {
                    importBackupLauncher.launch(arrayOf("application/zip", "application/octet-stream", "*/*"))
                }
            }

            HardwareToggleTile(
                label = "PER-APP AUTO-MOD RULES (${appRules.size})",
                enabled = showRules,
                palette = palette,
                modifier = Modifier.fillMaxWidth(),
            ) { showRules = !showRules }

            AnimatedVisibility(
                visible = showRules,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically(),
            ) {
                HardwareCard(palette = palette) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "BIND PACKAGE (E.G. com.termux) TO ACTIVE PRESET",
                            fontFamily = DotoFontFamily,
                            fontSize = 9.sp,
                            color = palette.textMuted,
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(6.dp))
                                .background(palette.background)
                                .border(0.75.dp, palette.keyBorder, RoundedCornerShape(6.dp))
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                        ) {
                            if (rulePackage.isEmpty()) {
                                Text("com.termux", fontFamily = JetBrainsMonoFontFamily, fontSize = 11.sp, color = palette.textMuted)
                            }
                            BasicTextField(
                                value = rulePackage,
                                onValueChange = { rulePackage = it },
                                singleLine = true,
                                textStyle = TextStyle(fontFamily = JetBrainsMonoFontFamily, fontSize = 11.sp, color = palette.textPrimary),
                                cursorBrush = SolidColor(palette.ledAccent),
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                        SegmentedSelectorRow(
                            options = listOf("TERM", "WRITER", "COLEMAK", "DARK"),
                            selectedIndex = when (ruleLayoutId) {
                                "builtin_terminal_mono" -> 0
                                "builtin_writers_deck" -> 1
                                "builtin_colemak_dh" -> 2
                                else -> 3
                            },
                            palette = palette,
                            onSelect = { idx ->
                                ruleLayoutId = listOf(
                                    "builtin_terminal_mono",
                                    "builtin_writers_deck",
                                    "builtin_colemak_dh",
                                    "builtin_qwerty",
                                )[idx]
                            },
                        )
                        HardwareButton("ADD APP RULE", palette, primary = true, modifier = Modifier.fillMaxWidth()) {
                            val pkg = rulePackage.trim()
                            if (pkg.isNotEmpty()) {
                                val themeId = when (ruleLayoutId) {
                                    "builtin_terminal_mono" -> "builtin_theme_terminal_mono"
                                    else -> ""
                                }
                                scope.launch(Dispatchers.IO) {
                                    db.appModRuleDao().upsert(
                                        AppModRuleEntity(pkg, ruleLayoutId, themeId, settings.activeMacroModId, System.currentTimeMillis()),
                                    )
                                }
                                rulePackage = ""
                                statusMsg = "RULE SAVED: $pkg"
                            }
                        }
                        appRules.forEach { r ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(r.packageName, fontFamily = JetBrainsMonoFontFamily, fontSize = 11.sp, color = palette.textPrimary)
                                    Text(r.layoutModId, fontFamily = DotoFontFamily, fontSize = 8.5.sp, color = palette.textMuted)
                                }
                                MiniPill("DEL", false, palette) {
                                    scope.launch(Dispatchers.IO) { db.appModRuleDao().deleteByPackage(r.packageName) }
                                }
                            }
                        }
                    }
                }
            }

            if (statusMsg.isNotEmpty()) {
                Text(
                    text = statusMsg,
                    fontFamily = DotoFontFamily,
                    fontSize = 10.sp,
                    color = if (statusMsg.startsWith("ERR")) palette.ledAccent else palette.textSecondary,
                )
            }

            SegmentedSelectorRow(
                options = listOf("LAYOUT", "THEME", "SOUND", "MACRO"),
                selectedIndex = when (filterCategory) {
                    ModCategory.LAYOUT -> 0
                    ModCategory.THEME -> 1
                    ModCategory.SOUND -> 2
                    ModCategory.MACRO -> 3
                    ModCategory.PACK -> 0
                },
                palette = palette,
                onSelect = { idx ->
                    filterCategory = listOf(ModCategory.LAYOUT, ModCategory.THEME, ModCategory.SOUND, ModCategory.MACRO)[idx]
                },
            )

            val filtered = allMods.filter { it.category == filterCategory.name }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (filtered.isEmpty()) {
                    item {
                        HardwareCard(palette = palette) {
                            Text(
                                text = "NO ${filterCategory.label} INSTALLED — IMPORT .MKEY / .JSON OR BUILD IN STUDIO",
                                fontFamily = DotoFontFamily,
                                fontSize = 10.sp,
                                color = palette.textMuted,
                            )
                        }
                    }
                }
                items(filtered, key = { it.id }) { mod ->
                    val isActive = when (filterCategory) {
                        ModCategory.LAYOUT -> settings.activeLayoutModId == mod.id
                        ModCategory.THEME -> settings.activeThemeModId == mod.id
                        ModCategory.SOUND -> settings.activeSoundModId == mod.id
                        ModCategory.MACRO -> settings.activeMacroModId == mod.id
                        ModCategory.PACK -> false
                    }
                    ModCard(
                        mod = mod,
                        isActive = isActive,
                        palette = palette,
                        onToggleUse = {
                            scope.launch {
                                when (filterCategory) {
                                    ModCategory.LAYOUT -> prefs.setActiveLayoutMod(if (isActive) "builtin_qwerty" else mod.id)
                                    ModCategory.THEME -> prefs.setActiveThemeMod(if (isActive) "" else mod.id)
                                    ModCategory.SOUND -> prefs.setActiveSoundMod(if (isActive) "" else mod.id)
                                    ModCategory.MACRO -> prefs.setActiveMacroMod(if (isActive) "builtin_macros" else mod.id)
                                    ModCategory.PACK -> Unit
                                }
                            }
                        },
                        onEdit = { editingMod = mod },
                        onExport = {
                            pendingExportMod = mod
                            exportLauncher.launch("${mod.id}.mkey")
                        },
                        onDelete = {
                            scope.launch(Dispatchers.IO) {
                                db.modDao().deleteById(mod.id)
                            }
                        },
                    )
                }
            }
        }

        editingMod?.let { target ->
            val cat = runCatching { ModCategory.valueOf(target.category) }.getOrDefault(ModCategory.LAYOUT)
            JsonEditorOverlay(
                title = "EDIT ${target.name}",
                category = cat,
                initialJson = target.rawJson,
                palette = palette,
                onResetDefault = if (target.isBuiltIn) {
                    { BuiltInMods.builtInById(target.id)?.rawJson ?: target.rawJson }
                } else {
                    null
                },
                onSave = { updatedJson ->
                    scope.launch(Dispatchers.IO) {
                        db.modDao().upsert(target.copy(rawJson = updatedJson, updatedAt = System.currentTimeMillis()))
                    }
                    statusMsg = "SAVED ${target.name}"
                    editingMod = null
                },
                onClose = { editingMod = null },
            )
        }
    }
}

@Composable
private fun ModCard(
    mod: InstalledModEntity,
    isActive: Boolean,
    palette: KbdPalette,
    onToggleUse: () -> Unit,
    onEdit: () -> Unit,
    onExport: () -> Unit,
    onDelete: () -> Unit,
) {
    HardwareCard(palette = palette, highlightBorder = isActive) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = mod.name,
                        fontFamily = DotoFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        color = if (isActive) palette.ledAccent else palette.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "BY ${mod.author.uppercase()} · V${mod.version}${if (mod.isBuiltIn) " · BUILT-IN" else ""}",
                        fontFamily = DotoFontFamily,
                        fontSize = 9.sp,
                        color = palette.textMuted,
                    )
                }
                MiniPill(
                    label = if (isActive) "ACTIVE" else "USE",
                    active = isActive,
                    palette = palette,
                    onClick = onToggleUse,
                )
            }
            if (mod.description.isNotBlank()) {
                Text(
                    text = mod.description,
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 11.sp,
                    color = palette.textSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                MiniPill("EDIT JSON", false, palette, onEdit)
                MiniPill("EXPORT", false, palette, onExport)
                if (!mod.isBuiltIn) {
                    MiniPill("DELETE", false, palette, onDelete)
                }
            }
        }
    }
}

@Composable
private fun MiniPill(
    label: String,
    active: Boolean,
    palette: KbdPalette,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(5.dp)
    Box(
        modifier = Modifier
            .clip(shape)
            .background(if (active) palette.ledAccent.copy(alpha = 0.16f) else palette.surfaceAlt)
            .border(1.dp, if (active) palette.ledAccent else palette.keyBorder, shape)
            .clickable { onClick() }
            .padding(horizontal = 8.dp, vertical = 5.dp),
    ) {
        Text(
            text = label,
            fontFamily = DotoFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 9.sp,
            color = if (active) palette.ledAccent else palette.textSecondary,
        )
    }
}
