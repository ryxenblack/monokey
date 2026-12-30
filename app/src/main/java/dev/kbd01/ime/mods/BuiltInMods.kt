package dev.kbd01.ime.mods

import dev.kbd01.ime.data.db.InstalledModEntity

/**
 * 5 ready-to-use built-in presets shipped out of the box:
 *  1. Nothing Dark (Default)
 *  2. Terminal Mono (Dev Compact layout + amber/green monochrome theme)
 *  3. Minimal Stealth (borderless matte black + zero dot grid + subtle red LED)
 *  4. Colemak-DH Ergonomic
 *  5. Writer's Deck (dedicated punctuation/quote row + markdown-wrap macros)
 */
object BuiltInMods {
    private val row1Hints = listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "0")
    private val row2Hints = listOf("@", "#", "$", "_", "&", "-", "+", "(", ")")
    private val row3Hints = listOf("*", "\"", "'", ":", ";", "!", "?")

    val qwertyLayout = LayoutMod(
        id = "builtin_qwerty",
        name = "Nothing Dark (Default)",
        author = "Monokey",
        version = "1.0.0",
        description = "Standard 10-9-7 QWERTY layout with subtle number & symbol hints.",
        showUtilityRow = false,
        rows = listOf(
            LayoutRow(
                listOf("q", "w", "e", "r", "t", "y", "u", "i", "o", "p").mapIndexed { i, k ->
                    LayoutKey(label = k, output = k, longPress = row1Hints[i], widthWeight = 1f)
                },
            ),
            LayoutRow(
                listOf("a", "s", "d", "f", "g", "h", "j", "k", "l").mapIndexed { i, k ->
                    LayoutKey(label = k, output = k, longPress = row2Hints[i], widthWeight = 1f)
                },
            ),
            LayoutRow(
                buildList {
                    add(LayoutKey(label = "⇧", widthWeight = 1.5f, action = "SHIFT"))
                    listOf("z", "x", "c", "v", "b", "n", "m").forEachIndexed { i, k ->
                        add(LayoutKey(label = k, output = k, longPress = row3Hints[i], widthWeight = 1f))
                    }
                    add(LayoutKey(label = "⌫", widthWeight = 1.5f, action = "BACKSPACE"))
                },
            ),
            LayoutRow(
                listOf(
                    LayoutKey(label = "?123", widthWeight = 1.4f, action = "SYMBOLS_1"),
                    LayoutKey(label = ",", output = ",", widthWeight = 1f),
                    LayoutKey(label = "MONOKEY", output = " ", widthWeight = 4.2f, action = "SPACE"),
                    LayoutKey(label = ".", output = ".", longPress = "?", widthWeight = 1f),
                    LayoutKey(label = "↵", output = "\n", widthWeight = 1.5f, action = "ENTER"),
                ),
            ),
        ),
    )

    val colemakDhLayout = LayoutMod(
        id = "builtin_colemak_dh",
        name = "Colemak-DH Ergonomic",
        author = "Monokey",
        version = "1.0.0",
        description = "Ergonomic Colemak-DH alpha layout with low finger travel.",
        showUtilityRow = false,
        rows = listOf(
            LayoutRow(
                listOf("q", "w", "f", "p", "b", "j", "l", "u", "y", ";").mapIndexed { i, k ->
                    LayoutKey(label = k, output = k, longPress = row1Hints[i], widthWeight = 1f)
                },
            ),
            LayoutRow(
                listOf("a", "r", "s", "t", "g", "m", "n", "e", "i", "o").mapIndexed { i, k ->
                    LayoutKey(label = k, output = k, longPress = row2Hints.getOrElse(i) { "/" }, widthWeight = 1f)
                },
            ),
            LayoutRow(
                buildList {
                    add(LayoutKey(label = "⇧", widthWeight = 1.5f, action = "SHIFT"))
                    listOf("x", "c", "d", "v", "z", "k", "h").forEachIndexed { i, k ->
                        add(LayoutKey(label = k, output = k, longPress = row3Hints[i], widthWeight = 1f))
                    }
                    add(LayoutKey(label = "⌫", widthWeight = 1.5f, action = "BACKSPACE"))
                },
            ),
            LayoutRow(
                listOf(
                    LayoutKey(label = "?123", widthWeight = 1.4f, action = "SYMBOLS_1"),
                    LayoutKey(label = ",", output = ",", widthWeight = 1f),
                    LayoutKey(label = "COLEMAK-DH", output = " ", widthWeight = 4.2f, action = "SPACE"),
                    LayoutKey(label = ".", output = ".", longPress = "?", widthWeight = 1f),
                    LayoutKey(label = "↵", output = "\n", widthWeight = 1.5f, action = "ENTER"),
                ),
            ),
        ),
    )

    val devCompactLayout = LayoutMod(
        id = "builtin_terminal_mono",
        name = "Terminal Mono",
        author = "Monokey",
        version = "1.0.0",
        description = "Dev Compact layout with tab, brackets, slash, underscore, and cursor keys.",
        showUtilityRow = true,
        rows = listOf(
            LayoutRow(
                listOf(
                    LayoutKey(label = "CTL", widthWeight = 1.0f, action = "CTRL"),
                    LayoutKey(label = "⇥", output = "\t", widthWeight = 0.9f),
                    LayoutKey(label = "{", output = "{", widthWeight = 0.9f),
                    LayoutKey(label = "}", output = "}", widthWeight = 0.9f),
                    LayoutKey(label = "(", output = "(", widthWeight = 0.9f),
                    LayoutKey(label = ")", output = ")", widthWeight = 0.9f),
                    LayoutKey(label = "/", output = "/", widthWeight = 0.9f),
                    LayoutKey(label = "_", output = "_", widthWeight = 0.9f),
                    LayoutKey(label = "◂", widthWeight = 0.85f, action = "CURSOR_LEFT"),
                    LayoutKey(label = "▸", widthWeight = 0.85f, action = "CURSOR_RIGHT"),
                ),
            ),
            LayoutRow(
                listOf("q", "w", "e", "r", "t", "y", "u", "i", "o", "p").mapIndexed { i, k ->
                    LayoutKey(label = k, output = k, longPress = row1Hints[i], widthWeight = 1f)
                },
            ),
            LayoutRow(
                listOf("a", "s", "d", "f", "g", "h", "j", "k", "l").mapIndexed { i, k ->
                    LayoutKey(label = k, output = k, longPress = row2Hints[i], widthWeight = 1f)
                },
            ),
            LayoutRow(
                buildList {
                    add(LayoutKey(label = "⇧", widthWeight = 1.5f, action = "SHIFT"))
                    listOf("z", "x", "c", "v", "b", "n", "m").forEachIndexed { i, k ->
                        add(LayoutKey(label = k, output = k, longPress = row3Hints[i], widthWeight = 1f))
                    }
                    add(LayoutKey(label = "⌫", widthWeight = 1.5f, action = "BACKSPACE"))
                },
            ),
            LayoutRow(
                listOf(
                    LayoutKey(label = "?123", widthWeight = 1.3f, action = "SYMBOLS_1"),
                    LayoutKey(label = ";", output = ";", longPress = ":", widthWeight = 0.9f),
                    LayoutKey(label = "TERM.MONO", output = " ", widthWeight = 4.0f, action = "SPACE"),
                    LayoutKey(label = ".", output = ".", longPress = "->", widthWeight = 0.9f),
                    LayoutKey(label = "=", output = "=", longPress = "=>", widthWeight = 0.9f),
                    LayoutKey(label = "↵", output = "\n", widthWeight = 1.4f, action = "ENTER"),
                ),
            ),
        ),
    )

    val writersDeckLayout = LayoutMod(
        id = "builtin_writers_deck",
        name = "Writer's Deck",
        author = "Monokey",
        version = "1.0.0",
        description = "Dedicated punctuation/quote row with markdown-wrap macro keys.",
        showUtilityRow = true,
        rows = listOf(
            LayoutRow(
                listOf(
                    LayoutKey(label = "“", output = "\"", widthWeight = 1f),
                    LayoutKey(label = "’", output = "'", widthWeight = 1f),
                    LayoutKey(label = "—", output = "—", widthWeight = 1f),
                    LayoutKey(label = ":", output = ":", widthWeight = 1f),
                    LayoutKey(label = ";", output = ";", widthWeight = 1f),
                    LayoutKey(label = "!", output = "!", widthWeight = 1f),
                    LayoutKey(label = "?", output = "?", widthWeight = 1f),
                    LayoutKey(label = "**", widthWeight = 1.1f, action = "MACRO:wrap_bold"),
                    LayoutKey(label = "MD", widthWeight = 1.1f, action = "MACRO:md_link"),
                ),
            ),
            LayoutRow(
                listOf("q", "w", "e", "r", "t", "y", "u", "i", "o", "p").mapIndexed { i, k ->
                    LayoutKey(label = k, output = k, longPress = row1Hints[i], widthWeight = 1f)
                },
            ),
            LayoutRow(
                listOf("a", "s", "d", "f", "g", "h", "j", "k", "l").mapIndexed { i, k ->
                    LayoutKey(label = k, output = k, longPress = row2Hints[i], widthWeight = 1f)
                },
            ),
            LayoutRow(
                buildList {
                    add(LayoutKey(label = "⇧", widthWeight = 1.5f, action = "SHIFT"))
                    listOf("z", "x", "c", "v", "b", "n", "m").forEachIndexed { i, k ->
                        add(LayoutKey(label = k, output = k, longPress = row3Hints[i], widthWeight = 1f))
                    }
                    add(LayoutKey(label = "⌫", widthWeight = 1.5f, action = "BACKSPACE"))
                },
            ),
            LayoutRow(
                listOf(
                    LayoutKey(label = "?123", widthWeight = 1.4f, action = "SYMBOLS_1"),
                    LayoutKey(label = ",", output = ",", widthWeight = 1f),
                    LayoutKey(label = "WRITER.DECK", output = " ", widthWeight = 4.2f, action = "SPACE"),
                    LayoutKey(label = ".", output = ".", longPress = "…", widthWeight = 1f),
                    LayoutKey(label = "↵", output = "\n", widthWeight = 1.5f, action = "ENTER"),
                ),
            ),
        ),
    )

    val defaultThemeMod = ThemeMod(
        id = "builtin_theme_monokey",
        name = "Nothing Dark (Default)",
        author = "Monokey",
        version = "1.0.0",
        description = "Matte #000000 canvas, #0C0C0C panel, #161616 keycaps, 0.75dp hairline, red LED.",
        bgHex = "#000000",
        keyBgHex = "#161616",
        keyPressedHex = "#222222",
        keyBorderHex = "#262626",
        textHex = "#F5F5F2",
        accentHex = "#D71921",
        ledHex = "#D71921",
        keyCornerRadiusDp = 7f,
        keyBorderWidthDp = 0.75f,
        dotGridSpacingDp = 14f,
        dotGridAlpha = 0.14f,
        blurRadiusDp = 45f,
        glassAlpha = 1f,
        fontAsset = "DOTO",
    )

    val terminalMonoThemeMod = ThemeMod(
        id = "builtin_theme_terminal_mono",
        name = "Terminal Mono",
        author = "Monokey",
        version = "1.0.0",
        description = "Monochrome phosphor-green/amber terminal surface for crisp coding sessions.",
        bgHex = "#080B09",
        keyBgHex = "#101612",
        keyPressedHex = "#1C2820",
        keyBorderHex = "#223428",
        textHex = "#7CFF9B",
        accentHex = "#34D399",
        ledHex = "#FFB000",
        keyCornerRadiusDp = 4f,
        keyBorderWidthDp = 0.75f,
        dotGridSpacingDp = 10f,
        dotGridAlpha = 0.16f,
        blurRadiusDp = 28f,
        glassAlpha = 1f,
        fontAsset = "JETBRAINS_MONO",
    )

    val minimalStealthThemeMod = ThemeMod(
        id = "builtin_theme_stealth",
        name = "Minimal Stealth",
        author = "Monokey",
        version = "1.0.0",
        description = "Borderless matte black canvas, zero dot grid, subtle red hardware LED.",
        bgHex = "#000000",
        keyBgHex = "#000000",
        keyPressedHex = "#161616",
        keyBorderHex = "#000000",
        textHex = "#D4D4D0",
        accentHex = "#D71921",
        ledHex = "#D71921",
        keyCornerRadiusDp = 6f,
        keyBorderWidthDp = 0f,
        dotGridSpacingDp = 0f,
        dotGridAlpha = 0f,
        blurRadiusDp = 0f,
        glassAlpha = 1f,
        fontAsset = "DOTO",
    )

    val defaultMacroMod = MacroMod(
        id = "builtin_macros",
        name = "Core Macros",
        author = "Monokey",
        version = "1.0.0",
        description = "Built-in wrapper macros, markdown bold/link, timestamp, and arrow expanders.",
        macros = listOf(
            MacroDef("wrap_parens", "WRAP ( )", listOf(MacroStep("WRAP_SELECTION", value = "(", suffix = ")"))),
            MacroDef("wrap_quotes", "WRAP \" \"", listOf(MacroStep("WRAP_SELECTION", value = "\"", suffix = "\""))),
            MacroDef("wrap_code", "CODE ` `", listOf(MacroStep("WRAP_SELECTION", value = "`", suffix = "`"))),
            MacroDef("wrap_bold", "BOLD ** **", listOf(MacroStep("WRAP_SELECTION", value = "**", suffix = "**"))),
            MacroDef("stamp", "TIMESTAMP", listOf(MacroStep("INSERT_TIMESTAMP", value = "yyyy-MM-dd HH:mm"))),
            MacroDef(
                "md_link",
                "MD LINK",
                listOf(
                    MacroStep("WRAP_SELECTION", value = "[", suffix = "]()"),
                    MacroStep("MOVE_CURSOR_LEFT", count = 1),
                ),
            ),
        ),
        regexExpanders = listOf(
            RegexExpander(pattern = """-->$""", replacement = "→"),
            RegexExpander(pattern = """<--$""", replacement = "←"),
        ),
    )

    fun seedEntities(): List<InstalledModEntity> {
        val now = System.currentTimeMillis()
        return listOf(
            InstalledModEntity(qwertyLayout.id, qwertyLayout.name, qwertyLayout.author, qwertyLayout.version, qwertyLayout.description, ModCategory.LAYOUT.name, true, true, "", ModValidator.toJson(qwertyLayout), now),
            InstalledModEntity(devCompactLayout.id, devCompactLayout.name, devCompactLayout.author, devCompactLayout.version, devCompactLayout.description, ModCategory.LAYOUT.name, true, true, "", ModValidator.toJson(devCompactLayout), now),
            InstalledModEntity(colemakDhLayout.id, colemakDhLayout.name, colemakDhLayout.author, colemakDhLayout.version, colemakDhLayout.description, ModCategory.LAYOUT.name, true, true, "", ModValidator.toJson(colemakDhLayout), now),
            InstalledModEntity(writersDeckLayout.id, writersDeckLayout.name, writersDeckLayout.author, writersDeckLayout.version, writersDeckLayout.description, ModCategory.LAYOUT.name, true, true, "", ModValidator.toJson(writersDeckLayout), now),

            InstalledModEntity(defaultThemeMod.id, defaultThemeMod.name, defaultThemeMod.author, defaultThemeMod.version, defaultThemeMod.description, ModCategory.THEME.name, true, true, "", ModValidator.toJson(defaultThemeMod), now),
            InstalledModEntity(terminalMonoThemeMod.id, terminalMonoThemeMod.name, terminalMonoThemeMod.author, terminalMonoThemeMod.version, terminalMonoThemeMod.description, ModCategory.THEME.name, true, true, "", ModValidator.toJson(terminalMonoThemeMod), now),
            InstalledModEntity(minimalStealthThemeMod.id, minimalStealthThemeMod.name, minimalStealthThemeMod.author, minimalStealthThemeMod.version, minimalStealthThemeMod.description, ModCategory.THEME.name, true, true, "", ModValidator.toJson(minimalStealthThemeMod), now),

            InstalledModEntity(defaultMacroMod.id, defaultMacroMod.name, defaultMacroMod.author, defaultMacroMod.version, defaultMacroMod.description, ModCategory.MACRO.name, true, true, "", ModValidator.toJson(defaultMacroMod), now),
        )
    }

    fun builtInById(id: String): InstalledModEntity? = seedEntities().firstOrNull { it.id == id }
}
