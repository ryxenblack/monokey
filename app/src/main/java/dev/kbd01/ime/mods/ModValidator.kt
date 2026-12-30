package dev.kbd01.ime.mods

object ModValidator {
    private val hexColorRegex = Regex("^#([0-9A-Fa-f]{6}|[0-9A-Fa-f]{8})$")
    private val allowedActions = setOf(
        "NONE", "SHIFT", "BACKSPACE", "ENTER", "SPACE", "CTRL",
        "CURSOR_LEFT", "CURSOR_RIGHT", "SYMBOLS_1", "SYMBOLS_2",
        "ALPHA", "UNDO", "REDO", "TRACKPAD", "SNIPPETS", "CLIPBOARD",
    )
    private val allowedMacroSteps = setOf(
        "INSERT_TEXT", "INSERT_TIMESTAMP", "WRAP_SELECTION",
        "MOVE_CURSOR_LEFT", "MOVE_CURSOR_RIGHT", "BACKSPACE",
    )

    fun parseLayoutMod(json: String): ModValidationResult<LayoutMod> {
        val errors = ArrayList<ModError>()
        val root = tryParseObject(json, errors) ?: return ModValidationResult.Err(errors)

        val id = reqStr(root, "id", errors).ifBlank { "custom_layout" }
        val name = reqStr(root, "name", errors)
        val author = optStr(root, "author", "Local")
        val version = optStr(root, "version", "1.0.0")
        val description = optStr(root, "description", "")
        val showUtilityRow = optBool(root, "showUtilityRow", false)

        val rowsNode = root.entries["rows"]
        val rows = ArrayList<LayoutRow>()
        if (rowsNode !is JsonValue.JArr || rowsNode.items.isEmpty()) {
            errors.add(ModError(rowsNode?.line ?: root.line, "rows", "Must be a non-empty array of key rows"))
        } else {
            rowsNode.items.forEachIndexed { rIdx, rVal ->
                val keysArr = when (rVal) {
                    is JsonValue.JArr -> rVal
                    is JsonValue.JObj -> rVal.entries["keys"] as? JsonValue.JArr
                    else -> null
                }
                if (keysArr == null || keysArr.items.isEmpty()) {
                    errors.add(ModError(rVal.line, "rows[$rIdx]", "Each row must be a non-empty array of keys"))
                } else {
                    val keys = ArrayList<LayoutKey>()
                    keysArr.items.forEachIndexed { kIdx, kVal ->
                        if (kVal !is JsonValue.JObj) {
                            errors.add(ModError(kVal.line, "rows[$rIdx][$kIdx]", "Key must be a JSON object"))
                        } else {
                            val label = optStr(kVal, "label", "")
                            val output = optStr(kVal, "output", label)
                            val longPress = optStr(kVal, "longPress", "")
                            val weight = optNum(kVal, "widthWeight", 1.0).toFloat()
                            val action = optStr(kVal, "action", "NONE").uppercase()
                            if (label.isEmpty() && action == "NONE") {
                                errors.add(ModError(kVal.line, "rows[$rIdx][$kIdx].label", "Key requires a label or action"))
                            }
                            if (weight !in 0.3f..8.0f) {
                                errors.add(ModError(kVal.line, "rows[$rIdx][$kIdx].widthWeight", "Must be between 0.3 and 8.0"))
                            }
                            if (action !in allowedActions && !action.startsWith("MACRO:")) {
                                errors.add(ModError(kVal.line, "rows[$rIdx][$kIdx].action", "Unknown action '$action'"))
                            }
                            keys.add(LayoutKey(label, output, longPress, weight.coerceIn(0.3f, 8.0f), action))
                        }
                    }
                    rows.add(LayoutRow(keys))
                }
            }
        }

        return if (errors.isEmpty()) {
            ModValidationResult.Ok(LayoutMod(id, name, author, version, description, showUtilityRow, rows))
        } else {
            ModValidationResult.Err(errors)
        }
    }

    fun parseThemeMod(json: String): ModValidationResult<ThemeMod> {
        val errors = ArrayList<ModError>()
        val root = tryParseObject(json, errors) ?: return ModValidationResult.Err(errors)

        val id = reqStr(root, "id", errors).ifBlank { "custom_theme" }
        val name = reqStr(root, "name", errors)
        val bgHex = checkHex(root, "bgHex", "#000000", errors)
        val keyBgHex = checkHex(root, "keyBgHex", "#141414", errors)
        val keyPressedHex = checkHex(root, "keyPressedHex", "#262626", errors)
        val keyBorderHex = checkHex(root, "keyBorderHex", "#262626", errors)
        val textHex = checkHex(root, "textHex", "#F5F5F2", errors)
        val accentHex = checkHex(root, "accentHex", "#D71921", errors)
        val ledHex = checkHex(root, "ledHex", "#D71921", errors)

        val corner = checkRange(root, "keyCornerRadiusDp", 7.0, 0.0, 24.0, errors).toFloat()
        val border = checkRange(root, "keyBorderWidthDp", 1.0, 0.0, 4.0, errors).toFloat()
        val dotSpacing = checkRange(root, "dotGridSpacingDp", 14.0, 0.0, 32.0, errors).toFloat()
        val dotAlpha = checkRange(root, "dotGridAlpha", 0.14, 0.0, 1.0, errors).toFloat()
        val blur = checkRange(root, "blurRadiusDp", 45.0, 0.0, 120.0, errors).toFloat()
        val glassAlpha = checkRange(root, "glassAlpha", 1.0, 0.1, 1.0, errors).toFloat()

        return if (errors.isEmpty()) {
            ModValidationResult.Ok(
                ThemeMod(
                    id = id,
                    name = name,
                    author = optStr(root, "author", "Local"),
                    version = optStr(root, "version", "1.0.0"),
                    description = optStr(root, "description", ""),
                    bgHex = bgHex,
                    keyBgHex = keyBgHex,
                    keyPressedHex = keyPressedHex,
                    keyBorderHex = keyBorderHex,
                    textHex = textHex,
                    accentHex = accentHex,
                    ledHex = ledHex,
                    keyCornerRadiusDp = corner,
                    keyBorderWidthDp = border,
                    dotGridSpacingDp = dotSpacing,
                    dotGridAlpha = dotAlpha,
                    blurRadiusDp = blur,
                    glassAlpha = glassAlpha,
                    fontAsset = optStr(root, "fontAsset", "DOTO"),
                ),
            )
        } else {
            ModValidationResult.Err(errors)
        }
    }

    fun parseMacroMod(json: String): ModValidationResult<MacroMod> {
        val errors = ArrayList<ModError>()
        val root = tryParseObject(json, errors) ?: return ModValidationResult.Err(errors)

        val id = reqStr(root, "id", errors).ifBlank { "custom_macros" }
        val name = reqStr(root, "name", errors)
        val macros = ArrayList<MacroDef>()
        val regexes = ArrayList<RegexExpander>()

        val mNode = root.entries["macros"]
        if (mNode is JsonValue.JArr) {
            mNode.items.forEachIndexed { idx, item ->
                if (item !is JsonValue.JObj) {
                    errors.add(ModError(item.line, "macros[$idx]", "Macro must be an object"))
                } else {
                    val mId = reqStr(item, "id", errors)
                    val label = optStr(item, "label", mId)
                    val stepsArr = item.entries["steps"] as? JsonValue.JArr
                    val steps = ArrayList<MacroStep>()
                    if (stepsArr == null || stepsArr.items.isEmpty()) {
                        errors.add(ModError(item.line, "macros[$idx].steps", "Must contain at least one step"))
                    } else {
                        stepsArr.items.forEachIndexed { sIdx, sVal ->
                            if (sVal !is JsonValue.JObj) {
                                errors.add(ModError(sVal.line, "macros[$idx].steps[$sIdx]", "Step must be an object"))
                            } else {
                                val type = optStr(sVal, "type", "").uppercase()
                                if (type !in allowedMacroSteps) {
                                    errors.add(ModError(sVal.line, "macros[$idx].steps[$sIdx].type", "Unknown step '$type'"))
                                }
                                steps.add(
                                    MacroStep(
                                        type = type,
                                        value = optStr(sVal, "value", ""),
                                        suffix = optStr(sVal, "suffix", ""),
                                        count = optNum(sVal, "count", 1.0).toInt().coerceIn(1, 32),
                                    ),
                                )
                            }
                        }
                    }
                    macros.add(MacroDef(mId, label, steps))
                }
            }
        }

        val rNode = root.entries["regexExpanders"]
        if (rNode is JsonValue.JArr) {
            rNode.items.forEachIndexed { idx, item ->
                if (item !is JsonValue.JObj) {
                    errors.add(ModError(item.line, "regexExpanders[$idx]", "Expander must be an object"))
                } else {
                    val pattern = reqStr(item, "pattern", errors)
                    val replacement = optStr(item, "replacement", "")
                    if (pattern.isNotEmpty() && runCatching { Regex(pattern) }.isFailure) {
                        errors.add(ModError(item.line, "regexExpanders[$idx].pattern", "Invalid regex syntax '$pattern'"))
                    }
                    regexes.add(RegexExpander(pattern, replacement))
                }
            }
        }

        return if (errors.isEmpty()) {
            ModValidationResult.Ok(
                MacroMod(
                    id = id,
                    name = name,
                    author = optStr(root, "author", "Local"),
                    version = optStr(root, "version", "1.0.0"),
                    description = optStr(root, "description", ""),
                    macros = macros,
                    regexExpanders = regexes,
                ),
            )
        } else {
            ModValidationResult.Err(errors)
        }
    }

    fun parseSoundPackMod(json: String): ModValidationResult<SoundPackMod> {
        val errors = ArrayList<ModError>()
        val root = tryParseObject(json, errors) ?: return ModValidationResult.Err(errors)

        val id = reqStr(root, "id", errors).ifBlank { "custom_sound" }
        val name = reqStr(root, "name", errors)
        val mapNode = root.entries["mappings"] as? JsonValue.JObj
        val mappings = LinkedHashMap<String, String>()
        if (mapNode == null || mapNode.entries.isEmpty()) {
            errors.add(ModError(root.line, "mappings", "Must map at least one key sound (key_default, key_space, etc.)"))
        } else {
            mapNode.entries.forEach { (k, v) ->
                if (v is JsonValue.JStr) {
                    val path = v.value
                    if (path.contains("..") || path.startsWith("/")) {
                        errors.add(ModError(v.line, "mappings.$k", "Relative path only (no '..' or leading '/')"))
                    } else {
                        mappings[k] = path
                    }
                } else {
                    errors.add(ModError(v.line, "mappings.$k", "Sound path must be a string"))
                }
            }
        }

        return if (errors.isEmpty()) {
            ModValidationResult.Ok(
                SoundPackMod(
                    id = id,
                    name = name,
                    author = optStr(root, "author", "Local"),
                    version = optStr(root, "version", "1.0.0"),
                    description = optStr(root, "description", ""),
                    mappings = mappings,
                ),
            )
        } else {
            ModValidationResult.Err(errors)
        }
    }

    fun safeParseLayoutOrDefault(json: String?): LayoutMod {
        if (json.isNullOrBlank()) return BuiltInMods.qwertyLayout
        return when (val r = parseLayoutMod(json)) {
            is ModValidationResult.Ok -> r.value
            is ModValidationResult.Err -> BuiltInMods.qwertyLayout
        }
    }

    fun safeParseThemeOrNull(json: String?): ThemeMod? {
        if (json.isNullOrBlank()) return null
        return when (val r = parseThemeMod(json)) {
            is ModValidationResult.Ok -> r.value
            is ModValidationResult.Err -> null
        }
    }

    fun safeParseMacroOrDefault(json: String?): MacroMod {
        if (json.isNullOrBlank()) return BuiltInMods.defaultMacroMod
        return when (val r = parseMacroMod(json)) {
            is ModValidationResult.Ok -> r.value
            is ModValidationResult.Err -> BuiltInMods.defaultMacroMod
        }
    }

    fun toJson(layout: LayoutMod): String = StrictJson.stringify(
        linkedMapOf(
            "id" to layout.id,
            "name" to layout.name,
            "author" to layout.author,
            "version" to layout.version,
            "description" to layout.description,
            "showUtilityRow" to layout.showUtilityRow,
            "rows" to layout.rows.map { row ->
                row.keys.map { k ->
                    linkedMapOf(
                        "label" to k.label,
                        "output" to k.output,
                        "longPress" to k.longPress,
                        "widthWeight" to k.widthWeight,
                        "action" to k.action,
                    )
                }
            },
        ),
    )

    fun toJson(theme: ThemeMod): String = StrictJson.stringify(
        linkedMapOf(
            "id" to theme.id,
            "name" to theme.name,
            "author" to theme.author,
            "version" to theme.version,
            "description" to theme.description,
            "bgHex" to theme.bgHex,
            "keyBgHex" to theme.keyBgHex,
            "keyPressedHex" to theme.keyPressedHex,
            "keyBorderHex" to theme.keyBorderHex,
            "textHex" to theme.textHex,
            "accentHex" to theme.accentHex,
            "ledHex" to theme.ledHex,
            "keyCornerRadiusDp" to theme.keyCornerRadiusDp,
            "keyBorderWidthDp" to theme.keyBorderWidthDp,
            "dotGridSpacingDp" to theme.dotGridSpacingDp,
            "dotGridAlpha" to theme.dotGridAlpha,
            "blurRadiusDp" to theme.blurRadiusDp,
            "glassAlpha" to theme.glassAlpha,
            "fontAsset" to theme.fontAsset,
        ),
    )

    fun toJson(macroMod: MacroMod): String = StrictJson.stringify(
        linkedMapOf(
            "id" to macroMod.id,
            "name" to macroMod.name,
            "author" to macroMod.author,
            "version" to macroMod.version,
            "description" to macroMod.description,
            "macros" to macroMod.macros.map { m ->
                linkedMapOf(
                    "id" to m.id,
                    "label" to m.label,
                    "steps" to m.steps.map { s ->
                        linkedMapOf(
                            "type" to s.type,
                            "value" to s.value,
                            "suffix" to s.suffix,
                            "count" to s.count,
                        )
                    },
                )
            },
            "regexExpanders" to macroMod.regexExpanders.map { r ->
                linkedMapOf("pattern" to r.pattern, "replacement" to r.replacement)
            },
        ),
    )

    fun toJson(manifest: ModManifest): String = StrictJson.stringify(
        linkedMapOf(
            "id" to manifest.id,
            "name" to manifest.name,
            "author" to manifest.author,
            "version" to manifest.version,
            "description" to manifest.description,
            "category" to manifest.category.name,
            "hasLayout" to manifest.hasLayout,
            "hasTheme" to manifest.hasTheme,
            "hasMacros" to manifest.hasMacros,
            "hasSounds" to manifest.hasSounds,
            "fontFile" to (manifest.fontFile ?: ""),
        ),
    )

    fun parseManifest(json: String): ModManifest? {
        val obj = runCatching { StrictJson.parse(json) as? JsonValue.JObj }.getOrNull() ?: return null
        val cat = runCatching { ModCategory.valueOf(optStr(obj, "category", "PACK").uppercase()) }.getOrDefault(ModCategory.PACK)
        return ModManifest(
            id = optStr(obj, "id", "mod_${System.currentTimeMillis()}"),
            name = optStr(obj, "name", "Imported Mod"),
            author = optStr(obj, "author", "Local"),
            version = optStr(obj, "version", "1.0.0"),
            description = optStr(obj, "description", ""),
            category = cat,
            hasLayout = optBool(obj, "hasLayout", false),
            hasTheme = optBool(obj, "hasTheme", false),
            hasMacros = optBool(obj, "hasMacros", false),
            hasSounds = optBool(obj, "hasSounds", false),
            fontFile = optStr(obj, "fontFile", "").takeIf { it.isNotEmpty() },
        )
    }

    private fun tryParseObject(json: String, errors: MutableList<ModError>): JsonValue.JObj? {
        val parsed = try {
            StrictJson.parse(json)
        } catch (e: JsonSyntaxException) {
            errors.add(ModError(e.line, "syntax", e.message))
            return null
        }
        if (parsed !is JsonValue.JObj) {
            errors.add(ModError(parsed.line, "root", "Top-level JSON value must be an object {}"))
            return null
        }
        return parsed
    }

    private fun reqStr(obj: JsonValue.JObj, key: String, errors: MutableList<ModError>): String {
        val v = obj.entries[key]
        if (v !is JsonValue.JStr || v.value.isBlank()) {
            errors.add(ModError(v?.line ?: obj.line, key, "Required non-empty string"))
            return ""
        }
        return v.value.trim()
    }

    private fun optStr(obj: JsonValue.JObj, key: String, fallback: String): String {
        val v = obj.entries[key]
        return if (v is JsonValue.JStr) v.value else fallback
    }

    private fun optBool(obj: JsonValue.JObj, key: String, fallback: Boolean): Boolean {
        val v = obj.entries[key]
        return if (v is JsonValue.JBool) v.value else fallback
    }

    private fun optNum(obj: JsonValue.JObj, key: String, fallback: Double): Double {
        val v = obj.entries[key]
        return if (v is JsonValue.JNum) v.value else fallback
    }

    private fun checkHex(obj: JsonValue.JObj, key: String, fallback: String, errors: MutableList<ModError>): String {
        val v = obj.entries[key] ?: return fallback
        if (v !is JsonValue.JStr || !hexColorRegex.matches(v.value)) {
            errors.add(ModError(v.line, key, "Invalid hex color (expected #RRGGBB or #AARRGGBB)"))
            return fallback
        }
        return v.value.uppercase()
    }

    private fun checkRange(
        obj: JsonValue.JObj,
        key: String,
        fallback: Double,
        min: Double,
        max: Double,
        errors: MutableList<ModError>,
    ): Double {
        val v = obj.entries[key] ?: return fallback
        if (v !is JsonValue.JNum) {
            errors.add(ModError(v.line, key, "Expected numeric value"))
            return fallback
        }
        if (v.value < min || v.value > max) {
            errors.add(ModError(v.line, key, "Must be between $min and $max"))
            return fallback
        }
        return v.value
    }
}
