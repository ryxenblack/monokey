package dev.kbd01.ime.feedback

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import dev.kbd01.ime.data.prefs.SoundProfile
import dev.kbd01.ime.mods.SoundPackMod
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

enum class SoundRole(val mappingKey: String) {
    DEFAULT("key_default"),
    SPACE("key_space"),
    BACKSPACE("key_backspace"),
    ENTER("key_enter"),
}

/**
 * Low-latency SoundPool engine supporting synthesized profiles (THOCK, CLICK, TICK, MUTE)
 * plus dynamic offline custom sound packs (.ogg / .wav) from .mkey mods.
 */
class SoundSynth(private val context: Context) {
    private val sampleRate = 22_050
    private val soundPool: SoundPool = SoundPool.Builder()
        .setMaxStreams(6)
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build(),
        )
        .build()

    private val builtInIds = HashMap<SoundProfile, Int>(4)
    private val customIds = HashMap<SoundRole, Int>(4)
    private var released = false

    init {
        loadBuiltIn(SoundProfile.THOCK) { generateThock() }
        loadBuiltIn(SoundProfile.CLICK) { generateClick() }
        loadBuiltIn(SoundProfile.TICK) { generateTick() }
    }

    private fun loadBuiltIn(profile: SoundProfile, generator: () -> ShortArray) {
        runCatching {
            val file = File(context.cacheDir, "monokey_snd_${profile.name.lowercase()}.wav")
            if (!file.exists()) writeWav(file, generator(), sampleRate)
            builtInIds[profile] = soundPool.load(file.absolutePath, 1)
        }
    }

    fun loadCustomPack(pack: SoundPackMod?, packDir: File?) {
        customIds.values.forEach { id -> runCatching { soundPool.unload(id) } }
        customIds.clear()
        if (pack == null || packDir == null || !packDir.exists()) return
        SoundRole.entries.forEach { role ->
            val rel = pack.mappings[role.mappingKey] ?: return@forEach
            val file = File(packDir, rel)
            if (file.exists() && file.extension.lowercase() in setOf("wav", "ogg")) {
                runCatching {
                    customIds[role] = soundPool.load(file.absolutePath, 1)
                }
            }
        }
    }

    fun play(
        profile: SoundProfile,
        isSpecialKey: Boolean = false,
        role: SoundRole = if (isSpecialKey) SoundRole.ENTER else SoundRole.DEFAULT,
    ) {
        if (released || profile == SoundProfile.MUTE) return
        val customId = customIds[role] ?: customIds[SoundRole.DEFAULT]
        if (customId != null) {
            soundPool.play(customId, 0.55f, 0.55f, 1, 0, 1.0f)
            return
        }
        val id = builtInIds[profile] ?: return
        val rate = when (role) {
            SoundRole.SPACE -> 0.80f
            SoundRole.BACKSPACE -> 0.88f
            SoundRole.ENTER -> 0.84f
            SoundRole.DEFAULT -> 1.0f
        }
        val vol = when (profile) {
            SoundProfile.THOCK -> if (isSpecialKey) 0.55f else 0.45f
            SoundProfile.CLICK -> if (isSpecialKey) 0.42f else 0.34f
            SoundProfile.TICK -> if (isSpecialKey) 0.36f else 0.28f
            SoundProfile.MUTE -> 0f
        }
        soundPool.play(id, vol, vol, 1, 0, rate)
    }

    fun release() {
        released = true
        soundPool.release()
    }

    private fun generateThock(): ShortArray {
        val len = (sampleRate * 0.036).toInt()
        val out = ShortArray(len)
        for (i in 0 until len) {
            val t = i.toDouble() / sampleRate
            val env = exp(-t * 145.0) * (1.0 - exp(-t * 2800.0))
            val freq = 195.0 * exp(-t * 22.0) + 92.0
            val body = sin(2.0 * PI * freq * t)
            val snap = sin(2.0 * PI * 1450.0 * t) * exp(-t * 680.0) * 0.28
            out[i] = ((body + snap) * env * 27_000.0).toInt().coerceIn(-32767, 32767).toShort()
        }
        return out
    }

    private fun generateClick(): ShortArray {
        val len = (sampleRate * 0.018).toInt()
        val out = ShortArray(len)
        for (i in 0 until len) {
            val t = i.toDouble() / sampleRate
            val env = exp(-t * 320.0) * (1.0 - exp(-t * 4500.0))
            val s = sin(2.0 * PI * 2150.0 * t) * 0.65 + sin(2.0 * PI * 980.0 * t) * 0.35
            out[i] = (s * env * 24_000.0).toInt().coerceIn(-32767, 32767).toShort()
        }
        return out
    }

    private fun generateTick(): ShortArray {
        val len = (sampleRate * 0.012).toInt()
        val out = ShortArray(len)
        for (i in 0 until len) {
            val t = i.toDouble() / sampleRate
            val env = exp(-t * 480.0)
            val s = sin(2.0 * PI * 3100.0 * t)
            out[i] = (s * env * 19_000.0).toInt().coerceIn(-32767, 32767).toShort()
        }
        return out
    }

    private fun writeWav(file: File, pcm: ShortArray, rate: Int) {
        val dataSize = pcm.size * 2
        val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN).apply {
            put("RIFF".toByteArray(Charsets.US_ASCII))
            putInt(36 + dataSize)
            put("WAVE".toByteArray(Charsets.US_ASCII))
            put("fmt ".toByteArray(Charsets.US_ASCII))
            putInt(16)
            putShort(1)
            putShort(1)
            putInt(rate)
            putInt(rate * 2)
            putShort(2)
            putShort(16)
            put("data".toByteArray(Charsets.US_ASCII))
            putInt(dataSize)
        }
        FileOutputStream(file).use { fos ->
            fos.write(header.array())
            val buf = ByteBuffer.allocate(dataSize).order(ByteOrder.LITTLE_ENDIAN)
            for (s in pcm) buf.putShort(s)
            fos.write(buf.array())
        }
    }
}
