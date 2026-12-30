package dev.kbd01.ime.mods

import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/**
 * Offline `.mkey` (ZIP pack) reader/writer with path-traversal protection.
 */
object MkeyPackager {
    data class UnpackedMod(
        val manifest: ModManifest,
        val layoutJson: String? = null,
        val themeJson: String? = null,
        val macrosJson: String? = null,
        val soundsJson: String? = null,
        val fontFile: File? = null,
        val dir: File,
    )

    fun exportPack(
        out: OutputStream,
        manifest: ModManifest,
        layoutJson: String? = null,
        themeJson: String? = null,
        macrosJson: String? = null,
        soundsJson: String? = null,
        fontFile: File? = null,
        soundFiles: Map<String, File> = emptyMap(),
    ) {
        ZipOutputStream(out.buffered()).use { zos ->
            fun putText(entryName: String, text: String) {
                zos.putNextEntry(ZipEntry(entryName))
                zos.write(text.toByteArray(Charsets.UTF_8))
                zos.closeEntry()
            }

            val resolvedManifest = manifest.copy(
                hasLayout = layoutJson != null,
                hasTheme = themeJson != null,
                hasMacros = macrosJson != null,
                hasSounds = soundsJson != null && soundFiles.isNotEmpty(),
                fontFile = if (fontFile?.exists() == true) "font.${fontFile.extension.lowercase().ifBlank { "ttf" }}" else manifest.fontFile,
            )
            putText("manifest.json", ModValidator.toJson(resolvedManifest))
            layoutJson?.let { putText("layout.json", it) }
            themeJson?.let { putText("theme.json", it) }
            macrosJson?.let { putText("macros.json", it) }
            soundsJson?.let { putText("sounds.json", it) }

            if (fontFile?.exists() == true) {
                val entryName = resolvedManifest.fontFile ?: "font.ttf"
                zos.putNextEntry(ZipEntry(entryName))
                fontFile.inputStream().use { it.copyTo(zos) }
                zos.closeEntry()
            }
            soundFiles.forEach { (relPath, file) ->
                if (file.exists() && !relPath.contains("..") && !relPath.startsWith("/")) {
                    zos.putNextEntry(ZipEntry(relPath))
                    file.inputStream().use { it.copyTo(zos) }
                    zos.closeEntry()
                }
            }
        }
    }

    fun unpackPack(input: InputStream, targetDir: File): Result<UnpackedMod> = runCatching {
        if (targetDir.exists()) targetDir.deleteRecursively()
        targetDir.mkdirs()

        val canonicalRoot = targetDir.canonicalPath
        ZipInputStream(input.buffered()).use { zis ->
            var entry = zis.nextEntry
            var totalBytes = 0L
            val maxTotalBytes = 25L * 1024L * 1024L // 25 MB safety cap
            while (entry != null) {
                val name = entry.name
                require(!name.contains("..") && !name.startsWith("/")) {
                    "Unsafe path inside .mkey pack: $name"
                }
                val outFile = File(targetDir, name)
                require(outFile.canonicalPath.startsWith(canonicalRoot)) {
                    "Path escape blocked: $name"
                }
                if (entry.isDirectory) {
                    outFile.mkdirs()
                } else {
                    outFile.parentFile?.mkdirs()
                    outFile.outputStream().use { out ->
                        val buf = ByteArray(8192)
                        while (true) {
                            val r = zis.read(buf)
                            if (r <= 0) break
                            totalBytes += r
                            require(totalBytes <= maxTotalBytes) { ".mkey archive exceeds 25 MB limit" }
                            out.write(buf, 0, r)
                        }
                    }
                }
                zis.closeEntry()
                entry = zis.nextEntry
            }
        }

        val layoutJson = File(targetDir, "layout.json").takeIf { it.exists() }?.readText(Charsets.UTF_8)
        val themeJson = File(targetDir, "theme.json").takeIf { it.exists() }?.readText(Charsets.UTF_8)
        val macrosJson = File(targetDir, "macros.json").takeIf { it.exists() }?.readText(Charsets.UTF_8)
        val soundsJson = File(targetDir, "sounds.json").takeIf { it.exists() }?.readText(Charsets.UTF_8)
        val manifestRaw = File(targetDir, "manifest.json").takeIf { it.exists() }?.readText(Charsets.UTF_8)
        val manifest = manifestRaw?.let { ModValidator.parseManifest(it) } ?: ModManifest(
            id = "pack_${System.currentTimeMillis()}",
            name = "Imported Pack",
            author = "Local",
            version = "1.0.0",
            description = "",
            category = when {
                themeJson != null && layoutJson == null && macrosJson == null && soundsJson == null -> ModCategory.THEME
                layoutJson != null && themeJson == null && macrosJson == null && soundsJson == null -> ModCategory.LAYOUT
                macrosJson != null && themeJson == null && layoutJson == null && soundsJson == null -> ModCategory.MACRO
                soundsJson != null && themeJson == null && layoutJson == null && macrosJson == null -> ModCategory.SOUND
                else -> ModCategory.PACK
            },
            hasLayout = layoutJson != null,
            hasTheme = themeJson != null,
            hasMacros = macrosJson != null,
            hasSounds = soundsJson != null,
        )

        val fontFile = manifest.fontFile?.let { File(targetDir, it).takeIf { f -> f.exists() } }
            ?: targetDir.listFiles()?.firstOrNull { it.extension.lowercase() in setOf("ttf", "otf") }

        UnpackedMod(
            manifest = manifest,
            layoutJson = layoutJson,
            themeJson = themeJson,
            macrosJson = macrosJson,
            soundsJson = soundsJson,
            fontFile = fontFile,
            dir = targetDir,
        )
    }
}
