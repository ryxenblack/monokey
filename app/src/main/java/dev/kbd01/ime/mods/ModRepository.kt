package dev.kbd01.ime.mods

import android.content.Context
import android.net.Uri
import dev.kbd01.ime.data.db.InstalledModEntity
import dev.kbd01.ime.data.db.ModDao
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

class ModRepository(
    private val context: Context,
    private val modDao: ModDao,
) {
    private val modsRoot: File = File(context.filesDir, "mods").apply { mkdirs() }
    private val fontsRoot: File = File(context.filesDir, "fonts").apply { mkdirs() }

    suspend fun ensureBuiltInsSeeded() = withContext(Dispatchers.IO) {
        BuiltInMods.seedEntities().forEach { entity ->
            if (modDao.getById(entity.id) == null) {
                modDao.upsert(entity)
            }
        }
    }

    suspend fun importFontFromUri(uri: Uri, preferredName: String = "custom_font.ttf"): Result<File> =
        withContext(Dispatchers.IO) {
            runCatching {
                val safeName = preferredName.replace(Regex("[^a-zA-Z0-9._-]"), "_")
                val dest = File(fontsRoot, "${System.currentTimeMillis()}_$safeName")
                context.contentResolver.openInputStream(uri)?.use { input ->
                    dest.outputStream().use { output -> input.copyTo(output) }
                } ?: error("Cannot open selected font file")
                require(dest.length() in 1024..(15 * 1024 * 1024)) { "Invalid font file size" }
                dest
            }
        }

    suspend fun importModFromUri(uri: Uri, displayName: String?): Result<List<InstalledModEntity>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val isZip = displayName?.lowercase()?.endsWith(".mkey") == true ||
                    displayName?.lowercase()?.endsWith(".zip") == true

                val bytes = context.contentResolver.openInputStream(uri)?.use { input ->
                    val maxBytes = 25 * 1024 * 1024
                    val out = java.io.ByteArrayOutputStream()
                    val buf = ByteArray(8192)
                    var total = 0
                    while (true) {
                        val r = input.read(buf)
                        if (r <= 0) break
                        total += r
                        require(total <= maxBytes) { "Mod file exceeds 25 MB safety limit" }
                        out.write(buf, 0, r)
                    }
                    out.toByteArray()
                } ?: error("Unable to read selected file")
                val looksLikeZip = bytes.size >= 4 && bytes[0] == 0x50.toByte() && bytes[1] == 0x4B.toByte()

                if (isZip || looksLikeZip) {
                    val tempDir = File(modsRoot, "tmp_${System.currentTimeMillis()}")
                    val unpacked = MkeyPackager.unpackPack(bytes.inputStream(), tempDir).getOrThrow()
                    val finalDir = File(modsRoot, sanitizeId(unpacked.manifest.id)).apply {
                        if (exists()) deleteRecursively()
                    }
                    tempDir.renameTo(finalDir)
                    val inserted = ArrayList<InstalledModEntity>()
                    val now = System.currentTimeMillis()

                    unpacked.layoutJson?.let { raw ->
                        val res = ModValidator.parseLayoutMod(raw)
                        if (res is ModValidationResult.Ok) {
                            val entity = InstalledModEntity(
                                id = res.value.id,
                                name = res.value.name,
                                author = res.value.author,
                                version = res.value.version,
                                description = res.value.description,
                                category = ModCategory.LAYOUT.name,
                                isBuiltIn = false,
                                isEnabled = true,
                                storagePath = finalDir.absolutePath,
                                rawJson = raw,
                                updatedAt = now,
                            )
                            modDao.upsert(entity)
                            inserted.add(entity)
                        }
                    }
                    unpacked.themeJson?.let { raw ->
                        val res = ModValidator.parseThemeMod(raw)
                        if (res is ModValidationResult.Ok) {
                            val entity = InstalledModEntity(
                                id = res.value.id,
                                name = res.value.name,
                                author = res.value.author,
                                version = res.value.version,
                                description = res.value.description,
                                category = ModCategory.THEME.name,
                                isBuiltIn = false,
                                isEnabled = true,
                                storagePath = finalDir.absolutePath,
                                rawJson = raw,
                                updatedAt = now,
                            )
                            modDao.upsert(entity)
                            inserted.add(entity)
                        }
                    }
                    unpacked.macrosJson?.let { raw ->
                        val res = ModValidator.parseMacroMod(raw)
                        if (res is ModValidationResult.Ok) {
                            val entity = InstalledModEntity(
                                id = res.value.id,
                                name = res.value.name,
                                author = res.value.author,
                                version = res.value.version,
                                description = res.value.description,
                                category = ModCategory.MACRO.name,
                                isBuiltIn = false,
                                isEnabled = true,
                                storagePath = finalDir.absolutePath,
                                rawJson = raw,
                                updatedAt = now,
                            )
                            modDao.upsert(entity)
                            inserted.add(entity)
                        }
                    }
                    unpacked.soundsJson?.let { raw ->
                        val res = ModValidator.parseSoundPackMod(raw)
                        if (res is ModValidationResult.Ok) {
                            val entity = InstalledModEntity(
                                id = res.value.id,
                                name = res.value.name,
                                author = res.value.author,
                                version = res.value.version,
                                description = res.value.description,
                                category = ModCategory.SOUND.name,
                                isBuiltIn = false,
                                isEnabled = true,
                                storagePath = finalDir.absolutePath,
                                rawJson = raw,
                                updatedAt = now,
                            )
                            modDao.upsert(entity)
                            inserted.add(entity)
                        }
                    }
                    require(inserted.isNotEmpty()) { "Pack contained no valid layout/theme/macro/sound JSON" }
                    inserted
                } else {
                    val json = bytes.toString(Charsets.UTF_8)
                    val entity = detectAndValidateSingleJson(json)
                    modDao.upsert(entity)
                    listOf(entity)
                }
            }
        }

    fun detectAndValidateSingleJson(json: String): InstalledModEntity {
        val now = System.currentTimeMillis()
        when (val themeRes = ModValidator.parseThemeMod(json)) {
            is ModValidationResult.Ok -> if (json.contains("\"bgHex\"") || json.contains("\"keyBgHex\"")) {
                val t = themeRes.value
                return InstalledModEntity(t.id, t.name, t.author, t.version, t.description, ModCategory.THEME.name, false, true, "", json, now)
            }
            is ModValidationResult.Err -> Unit
        }
        when (val layoutRes = ModValidator.parseLayoutMod(json)) {
            is ModValidationResult.Ok -> {
                val l = layoutRes.value
                return InstalledModEntity(l.id, l.name, l.author, l.version, l.description, ModCategory.LAYOUT.name, false, true, "", json, now)
            }
            is ModValidationResult.Err -> Unit
        }
        when (val macroRes = ModValidator.parseMacroMod(json)) {
            is ModValidationResult.Ok -> if (json.contains("\"macros\"") || json.contains("\"regexExpanders\"")) {
                val m = macroRes.value
                return InstalledModEntity(m.id, m.name, m.author, m.version, m.description, ModCategory.MACRO.name, false, true, "", json, now)
            }
            is ModValidationResult.Err -> Unit
        }
        when (val sndRes = ModValidator.parseSoundPackMod(json)) {
            is ModValidationResult.Ok -> {
                val s = sndRes.value
                return InstalledModEntity(s.id, s.name, s.author, s.version, s.description, ModCategory.SOUND.name, false, true, "", json, now)
            }
            is ModValidationResult.Err -> error(sndRes.errors.joinToString("\n"))
        }
        error("JSON does not match layout, theme, macro, or sound schema")
    }

    suspend fun saveModFromStudio(
        manifest: ModManifest,
        layout: LayoutMod?,
        theme: ThemeMod?,
        macros: MacroMod?,
    ): InstalledModEntity = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val idBase = sanitizeId(manifest.id.ifBlank { manifest.name.lowercase().replace(' ', '_') })
        val savedList = ArrayList<InstalledModEntity>()

        theme?.let {
            val t = it.copy(id = "${idBase}_theme", name = manifest.name, author = manifest.author, version = manifest.version, description = manifest.description)
            val entity = InstalledModEntity(t.id, t.name, t.author, t.version, t.description, ModCategory.THEME.name, false, true, "", ModValidator.toJson(t), now)
            modDao.upsert(entity)
            savedList.add(entity)
        }
        layout?.let {
            val l = it.copy(id = "${idBase}_layout", name = manifest.name, author = manifest.author, version = manifest.version, description = manifest.description)
            val entity = InstalledModEntity(l.id, l.name, l.author, l.version, l.description, ModCategory.LAYOUT.name, false, true, "", ModValidator.toJson(l), now)
            modDao.upsert(entity)
            savedList.add(entity)
        }
        macros?.let {
            val m = it.copy(id = "${idBase}_macros", name = manifest.name, author = manifest.author, version = manifest.version, description = manifest.description)
            val entity = InstalledModEntity(m.id, m.name, m.author, m.version, m.description, ModCategory.MACRO.name, false, true, "", ModValidator.toJson(m), now)
            modDao.upsert(entity)
            savedList.add(entity)
        }
        savedList.first()
    }

    suspend fun resolveActiveLayout(modId: String): LayoutMod = withContext(Dispatchers.IO) {
        val entity = modDao.getById(modId)
        if (entity == null || !entity.isEnabled) return@withContext BuiltInMods.qwertyLayout
        ModValidator.safeParseLayoutOrDefault(entity.rawJson)
    }

    suspend fun resolveActiveTheme(modId: String): ThemeMod? = withContext(Dispatchers.IO) {
        if (modId.isBlank()) return@withContext null
        val entity = modDao.getById(modId) ?: return@withContext null
        if (!entity.isEnabled) return@withContext null
        ModValidator.safeParseThemeOrNull(entity.rawJson)
    }

    suspend fun resolveActiveMacros(modId: String): MacroMod = withContext(Dispatchers.IO) {
        if (modId.isBlank()) return@withContext BuiltInMods.defaultMacroMod
        val entity = modDao.getById(modId) ?: return@withContext BuiltInMods.defaultMacroMod
        if (!entity.isEnabled) return@withContext BuiltInMods.defaultMacroMod
        ModValidator.safeParseMacroOrDefault(entity.rawJson)
    }

    suspend fun resolveActiveSoundPack(modId: String): Pair<SoundPackMod, File>? = withContext(Dispatchers.IO) {
        if (modId.isBlank()) return@withContext null
        val entity = modDao.getById(modId) ?: return@withContext null
        if (!entity.isEnabled || entity.storagePath.isBlank()) return@withContext null
        val res = ModValidator.parseSoundPackMod(entity.rawJson)
        if (res is ModValidationResult.Ok) res.value to File(entity.storagePath) else null
    }

    private fun sanitizeId(raw: String): String =
        raw.lowercase().replace(Regex("[^a-z0-9_-]"), "_").ifBlank { "mod_${System.currentTimeMillis()}" }
}
