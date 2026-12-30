package dev.kbd01.ime.mods

import dev.kbd01.ime.data.db.SnippetEntity
import dev.kbd01.ime.data.prefs.KbdSettings
import java.io.InputStream
import java.io.OutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/**
 * Portable full-profile `.mkey` backup bundler:
 * packages active theme, layout, geometry, toolbar order, swipe bindings, snippets, and macros
 * into a single offline ZIP file.
 */
object ProfileBackup {
    data class RestoredBackup(
        val settingsMap: Map<String, String>,
        val snippets: List<SnippetEntity>,
        val layoutJson: String?,
        val themeJson: String?,
        val macrosJson: String?,
    )

    fun exportBackup(
        out: OutputStream,
        settings: KbdSettings,
        snippets: List<SnippetEntity>,
        layoutJson: String?,
        themeJson: String?,
        macrosJson: String?,
    ) {
        val prefsMap = linkedMapOf(
            "themeId" to settings.themeId.name,
            "blurAccent" to settings.blurAccent.name,
            "blurIntensity" to settings.blurIntensity.toString(),
            "dotGridDensity" to settings.dotGridDensity.name,
            "keycapStyle" to settings.keycapStyle.name,
            "keyHeightDp" to settings.keyHeightDp.toString(),
            "horizontalKeyGapDp" to settings.horizontalKeyGapDp.toString(),
            "verticalRowGapDp" to settings.verticalRowGapDp.toString(),
            "keyCornerRadiusDp" to settings.keyCornerRadiusDp.toString(),
            "bottomChinPaddingDp" to settings.bottomChinPaddingDp.toString(),
            "keyLegendScale" to settings.keyLegendScale.toString(),
            "toolbarSlots" to settings.toolbarSlots.joinToString(",") { it.name },
            "toolbarStyle" to settings.toolbarStyle.name,
            "hapticIntensity" to settings.hapticIntensity.name,
            "soundProfile" to settings.soundProfile.name,
            "autoCapEnabled" to settings.autoCapEnabled.toString(),
            "doubleSpacePeriodEnabled" to settings.doubleSpacePeriodEnabled.toString(),
            "showLongPressHints" to settings.showLongPressHints.toString(),
            "keyPopupPreviewEnabled" to settings.keyPopupPreviewEnabled.toString(),
            "spaceSwipeLeftAction" to settings.spaceSwipeLeftAction.name,
            "spaceSwipeRightAction" to settings.spaceSwipeRightAction.name,
            "spaceSwipeUpAction" to settings.spaceSwipeUpAction.name,
            "backspaceSwipeAction" to settings.backspaceSwipeAction.name,
            "activeLayoutModId" to settings.activeLayoutModId,
            "activeThemeModId" to settings.activeThemeModId,
            "activeMacroModId" to settings.activeMacroModId,
        )

        val backupJson = StrictJson.stringify(
            linkedMapOf(
                "version" to 1,
                "app" to "Monokey",
                "settings" to prefsMap,
                "snippets" to snippets.map {
                    linkedMapOf(
                        "trigger" to it.trigger,
                        "expansion" to it.expansion,
                        "isDynamic" to it.isDynamic,
                    )
                },
            ),
        )

        ZipOutputStream(out.buffered()).use { zos ->
            fun putText(name: String, text: String) {
                zos.putNextEntry(ZipEntry(name))
                zos.write(text.toByteArray(Charsets.UTF_8))
                zos.closeEntry()
            }
            putText("backup.json", backupJson)
            layoutJson?.let { putText("layout.json", it) }
            themeJson?.let { putText("theme.json", it) }
            macrosJson?.let { putText("macros.json", it) }
        }
    }

    fun importBackup(input: InputStream): Result<RestoredBackup> = runCatching {
        var backupRaw: String? = null
        var layoutJson: String? = null
        var themeJson: String? = null
        var macrosJson: String? = null

        ZipInputStream(input.buffered()).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                require(!entry.name.contains("..") && !entry.name.startsWith("/")) {
                    "Unsafe path in backup: ${entry.name}"
                }
                when (entry.name) {
                    "backup.json" -> backupRaw = zis.readBytes().toString(Charsets.UTF_8)
                    "layout.json" -> layoutJson = zis.readBytes().toString(Charsets.UTF_8)
                    "theme.json" -> themeJson = zis.readBytes().toString(Charsets.UTF_8)
                    "macros.json" -> macrosJson = zis.readBytes().toString(Charsets.UTF_8)
                }
                zis.closeEntry()
                entry = zis.nextEntry
            }
        }

        val raw = requireNotNull(backupRaw) { "Backup archive missing backup.json" }
        val root = StrictJson.parse(raw) as? JsonValue.JObj ?: error("Invalid backup.json root")
        val settingsMap = LinkedHashMap<String, String>()
        (root.entries["settings"] as? JsonValue.JObj)?.entries?.forEach { (k, v) ->
            if (v is JsonValue.JStr) settingsMap[k] = v.value
        }

        val snippets = ArrayList<SnippetEntity>()
        (root.entries["snippets"] as? JsonValue.JArr)?.items?.forEach { item ->
            if (item is JsonValue.JObj) {
                val trig = (item.entries["trigger"] as? JsonValue.JStr)?.value ?: return@forEach
                val exp = (item.entries["expansion"] as? JsonValue.JStr)?.value ?: return@forEach
                val dyn = (item.entries["isDynamic"] as? JsonValue.JBool)?.value ?: false
                snippets.add(SnippetEntity(trigger = trig, expansion = exp, isDynamic = dyn))
            }
        }

        RestoredBackup(
            settingsMap = settingsMap,
            snippets = snippets,
            layoutJson = layoutJson,
            themeJson = themeJson,
            macrosJson = macrosJson,
        )
    }
}
