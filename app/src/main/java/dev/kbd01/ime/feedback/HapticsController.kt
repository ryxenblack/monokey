package dev.kbd01.ime.feedback

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager

/**
 * Hardware-nuanced haptics using VibrationEffect.Composition:
 * - Letters: crisp light PRIMITIVE_TICK
 * - Space / Enter / Backspace: deeper PRIMITIVE_CLICK
 * - Caps Lock / SEL lock-in: crisp double-pulse micro-tap
 */
class HapticsController(context: Context) {
    private val vibrator: Vibrator? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        context.getSystemService(VibratorManager::class.java)?.defaultVibrator
    } else {
        @Suppress("DEPRECATION")
        context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
    }

    private val supportsClick: Boolean =
        vibrator?.areAllPrimitivesSupported(VibrationEffect.Composition.PRIMITIVE_CLICK) == true
    private val supportsTick: Boolean =
        vibrator?.areAllPrimitivesSupported(VibrationEffect.Composition.PRIMITIVE_TICK) == true
    private val supportsLowTick: Boolean =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            vibrator?.areAllPrimitivesSupported(VibrationEffect.Composition.PRIMITIVE_LOW_TICK) == true
        } else {
            false
        }

    fun keyTap(strength: Float, isSpecialKey: Boolean = false) {
        if (strength <= 0.02f || vibrator?.hasVibrator() != true) return
        val scale = strength.coerceIn(0.08f, 1f)
        val effect = when {
            isSpecialKey && supportsClick -> {
                VibrationEffect.startComposition()
                    .addPrimitive(VibrationEffect.Composition.PRIMITIVE_CLICK, (scale * 0.72f).coerceIn(0.10f, 1f))
                    .compose()
            }
            !isSpecialKey && supportsTick -> {
                VibrationEffect.startComposition()
                    .addPrimitive(VibrationEffect.Composition.PRIMITIVE_TICK, (scale * 0.48f).coerceIn(0.08f, 1f))
                    .compose()
            }
            supportsClick -> {
                VibrationEffect.startComposition()
                    .addPrimitive(VibrationEffect.Composition.PRIMITIVE_CLICK, (scale * 0.50f).coerceIn(0.08f, 1f))
                    .compose()
            }
            else -> {
                val amp = (scale * if (isSpecialKey) 170f else 110f).toInt().coerceIn(1, 255)
                VibrationEffect.createOneShot(if (isSpecialKey) 13L else 8L, amp)
            }
        }
        vibrator.vibrate(effect)
    }

    /**
     * Crisp double-pulse micro-tap when snapping into Caps Lock or SEL mode.
     */
    fun modeLockPulse(strength: Float) {
        if (strength <= 0.02f || vibrator?.hasVibrator() != true) return
        val scale = strength.coerceIn(0.12f, 1f)
        val effect = if (supportsTick && supportsClick) {
            VibrationEffect.startComposition()
                .addPrimitive(VibrationEffect.Composition.PRIMITIVE_TICK, (scale * 0.45f).coerceIn(0.10f, 1f))
                .addPrimitive(VibrationEffect.Composition.PRIMITIVE_CLICK, (scale * 0.78f).coerceIn(0.15f, 1f), 42)
                .compose()
        } else {
            val a1 = (scale * 110f).toInt().coerceIn(1, 255)
            val a2 = (scale * 195f).toInt().coerceIn(1, 255)
            VibrationEffect.createWaveform(longArrayOf(0L, 10L, 38L, 14L), intArrayOf(0, a1, 0, a2), -1)
        }
        vibrator.vibrate(effect)
    }

    fun cursorTick(strength: Float) {
        if (strength <= 0.02f || vibrator?.hasVibrator() != true) return
        val scale = strength.coerceIn(0.08f, 1f)
        val effect = when {
            supportsLowTick && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
                VibrationEffect.startComposition()
                    .addPrimitive(VibrationEffect.Composition.PRIMITIVE_LOW_TICK, (scale * 0.46f).coerceIn(0.08f, 1f))
                    .compose()
            }
            supportsTick -> {
                VibrationEffect.startComposition()
                    .addPrimitive(VibrationEffect.Composition.PRIMITIVE_TICK, (scale * 0.36f).coerceIn(0.08f, 1f))
                    .compose()
            }
            else -> VibrationEffect.createOneShot(5L, (scale * 80f).toInt().coerceIn(1, 255))
        }
        vibrator.vibrate(effect)
    }
}
