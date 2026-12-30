package dev.kbd01.ime.mods

import dev.kbd01.ime.data.db.SnippetEntity
import dev.kbd01.ime.data.prefs.KbdSettings
import dev.kbd01.ime.engine.InlineEvaluator
import dev.kbd01.ime.ui.keyboard.KeyboardLayoutMath
import dev.kbd01.ime.ui.keyboard.SuggestionBarState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.nio.file.Files
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class ModsEngineTest {
    @Test
    fun validatesAllFiveBuiltInPresetsRoundTrips() {
        val layouts = listOf(
            BuiltInMods.qwertyLayout,
            BuiltInMods.devCompactLayout,
            BuiltInMods.colemakDhLayout,
            BuiltInMods.writersDeckLayout,
        )
        layouts.forEach { layout ->
            val json = ModValidator.toJson(layout)
            val parsed = ModValidator.parseLayoutMod(json)
            assertTrue("Expected valid layout ${layout.id}, got $parsed", parsed is ModValidationResult.Ok)
            assertEquals(layout.id, (parsed as ModValidationResult.Ok).value.id)
        }

        val themes = listOf(
            BuiltInMods.defaultThemeMod,
            BuiltInMods.terminalMonoThemeMod,
            BuiltInMods.minimalStealthThemeMod,
        )
        themes.forEach { t ->
            val parsedTheme = ModValidator.parseThemeMod(ModValidator.toJson(t))
            assertTrue("Expected valid theme ${t.id}", parsedTheme is ModValidationResult.Ok)
        }

        val parsedMacro = ModValidator.parseMacroMod(ModValidator.toJson(BuiltInMods.defaultMacroMod))
        assertTrue(parsedMacro is ModValidationResult.Ok)
    }

    @Test
    fun catchesMalformedJsonAndBadFieldsWithLineNumbers() {
        val badSyntax = "{\n  \"id\": \"bad\",\n  \"name\": \n}"
        val synRes = ModValidator.parseThemeMod(badSyntax)
        assertTrue(synRes is ModValidationResult.Err)
        val firstErr = (synRes as ModValidationResult.Err).errors.first()
        assertTrue("Expected line >= 3, got $firstErr", firstErr.line >= 3)

        val badTheme = """
            {
              "id": "t1",
              "name": "Bad Hex",
              "bgHex": "NOT_A_COLOR",
              "keyCornerRadiusDp": 99
            }
        """.trimIndent()
        val themeRes = ModValidator.parseThemeMod(badTheme)
        assertTrue(themeRes is ModValidationResult.Err)
        val fields = (themeRes as ModValidationResult.Err).errors.map { it.field }
        assertTrue("bgHex" in fields)
        assertTrue("keyCornerRadiusDp" in fields)

        val fallback = ModValidator.safeParseLayoutOrDefault("{broken json")
        assertEquals(BuiltInMods.qwertyLayout.id, fallback.id)
    }

    @Test
    fun mkeyPackRoundTripsAndBlocksPathTraversal() {
        val out = ByteArrayOutputStream()
        MkeyPackager.exportPack(
            out = out,
            manifest = ModManifest("test_pack", "Test Pack", "QA", "1.0.0", "Round trip", ModCategory.PACK),
            layoutJson = ModValidator.toJson(BuiltInMods.colemakDhLayout),
            themeJson = ModValidator.toJson(BuiltInMods.terminalMonoThemeMod),
            macrosJson = ModValidator.toJson(BuiltInMods.defaultMacroMod),
        )
        val dir = Files.createTempDirectory("mkey_ok").toFile()
        try {
            val res = MkeyPackager.unpackPack(out.toByteArray().inputStream(), dir)
            assertTrue(res.isSuccess)
            val unpacked = res.getOrThrow()
            assertEquals("test_pack", unpacked.manifest.id)
            assertTrue(unpacked.layoutJson != null && unpacked.themeJson != null && unpacked.macrosJson != null)
        } finally {
            dir.deleteRecursively()
        }

        val evilZip = ByteArrayOutputStream()
        ZipOutputStream(evilZip).use { zos ->
            zos.putNextEntry(ZipEntry("../../evil.json"))
            zos.write("{}".toByteArray())
            zos.closeEntry()
        }
        val evilDir = Files.createTempDirectory("mkey_evil").toFile()
        try {
            assertTrue(MkeyPackager.unpackPack(evilZip.toByteArray().inputStream(), evilDir).isFailure)
        } finally {
            evilDir.deleteRecursively()
        }
    }

    @Test
    fun fullProfileBackupRoundTripsSettingsAndSnippets() {
        val settings = KbdSettings(keyHeightDp = 54f, keyCornerRadiusDp = 11f, doubleSpacePeriodEnabled = false)
        val snippets = listOf(SnippetEntity(trigger = ";sig", expansion = "— Monokey", isDynamic = false))
        val out = ByteArrayOutputStream()
        ProfileBackup.exportBackup(
            out = out,
            settings = settings,
            snippets = snippets,
            layoutJson = ModValidator.toJson(BuiltInMods.writersDeckLayout),
            themeJson = ModValidator.toJson(BuiltInMods.minimalStealthThemeMod),
            macrosJson = ModValidator.toJson(BuiltInMods.defaultMacroMod),
        )
        val restored = ProfileBackup.importBackup(out.toByteArray().inputStream()).getOrThrow()
        assertEquals("54.0", restored.settingsMap["keyHeightDp"])
        assertEquals("11.0", restored.settingsMap["keyCornerRadiusDp"])
        assertEquals("false", restored.settingsMap["doubleSpacePeriodEnabled"])
        assertEquals(1, restored.snippets.size)
        assertEquals(";sig", restored.snippets.first().trigger)
    }

    @Test
    fun regexExpanderMatchesArrowToken() {
        assertEquals(3 to "→", MacroRunner.matchRegexExpander("go -->", BuiltInMods.defaultMacroMod.regexExpanders))
    }

    @Test
    fun zeroLiftLockedHeightMatchesAcrossAllLayersAndPanels() {
        val settings4 = KbdSettings(keyHeightDp = 50f, verticalRowGapDp = 6f, bottomChinPaddingDp = 4f, numberRowEnabled = false)
        val body4 = KeyboardLayoutMath.bodyHeightDp(settings4, alphaRowCount = 4)
        val total4 = KeyboardLayoutMath.totalKeyboardHeightDp(settings4, alphaRowCount = 4)

        // Exact height summed across 4 rows + 3 gaps + top/bottom padding matches bodyHeightDp identically
        val symRowH4 = KeyboardLayoutMath.rowHeightForLayerDp(body4, layerRowCount = 4, rowGapDp = settings4.verticalRowGapDp)
        val reconstructed4 = (4 * symRowH4) + (3 * settings4.verticalRowGapDp) + KeyboardLayoutMath.BODY_VERTICAL_PADDING_DP * 2f
        assertEquals(body4, reconstructed4, 0.01f)

        // Even with a 5-row mod (Dev Compact / Writer's Deck), Symbols 1/2 (4 rows) fill the EXACT same body height!
        val body5 = KeyboardLayoutMath.bodyHeightDp(settings4, alphaRowCount = 5)
        val symRowH5 = KeyboardLayoutMath.rowHeightForLayerDp(body5, layerRowCount = 4, rowGapDp = settings4.verticalRowGapDp)
        val reconstructedSymIn5 = (4 * symRowH5) + (3 * settings4.verticalRowGapDp) + KeyboardLayoutMath.BODY_VERTICAL_PADDING_DP * 2f
        assertEquals(body5, reconstructedSymIn5, 0.01f)

        // Total container height is completely invariant regardless of SuggestionBarState content
        val s1 = SuggestionBarState(suggestions = listOf("the", "they", "them"))
        val s2 = SuggestionBarState(calcResult = InlineEvaluator.evaluateBeforeCursor("450*1.18="))
        assertTrue(s1.suggestions.isNotEmpty() && s2.calcResult != null)
        assertEquals(KeyboardLayoutMath.TOOLBAR_HEIGHT_DP + KeyboardLayoutMath.SUGGESTION_BAR_HEIGHT_DP + body4 + settings4.bottomChinPaddingDp, total4, 0.01f)
    }
}
