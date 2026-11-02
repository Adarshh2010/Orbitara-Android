package com.orbitara.astrology.utils

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext

// ═══════════════════════════════════════════════════════════
//  iOS-style Haptic Feedback Utility
// ═══════════════════════════════════════════════════════════

enum class HapticFeedbackType {
    Light, Medium, Heavy, Success, Warning, Error, Selection, CelestialResonance, HarmonicPulse
}

/**
 * Haptics that feel like a watch crown, not a phone buzzing on a table.
 *
 * On Android 11+ every type is a short composition of the system's haptic primitives (click,
 * tick, slow rise), which the hardware renders as crisp taps; on 10 the predefined click effects;
 * older phones get a very short pulse. Long waveforms are never used: on most motors they read
 * as a cheap rattle. It follows the phone's own touch-feedback setting (and its intensity on
 * Android 13+), and drops a light tap that lands within 40 ms of the last, so fast scrolling or
 * double taps never stack into a buzz. Nothing here adds haptics; it only shapes the ones the
 * app already plays.
 */
class CosmicHapticManager(private val context: Context) {
    private val vibrator: Vibrator? = runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            (context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager).defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
        }
    }.getOrNull()

    private var lastAt = 0L

    private fun systemAllows(): Boolean = runCatching {
        android.provider.Settings.System.getInt(
            context.contentResolver, android.provider.Settings.System.HAPTIC_FEEDBACK_ENABLED, 1,
        ) != 0
    }.getOrDefault(true)

    fun play(type: HapticFeedbackType) {
        val v = vibrator ?: return
        if (!v.hasVibrator() || !systemAllows()) return
        val now = android.os.SystemClock.uptimeMillis()
        val light = type == HapticFeedbackType.Selection || type == HapticFeedbackType.Light
        if (light && now - lastAt < 40L) return
        lastAt = now
        runCatching {
            val effect = (if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) composed(v, type) else null)
                ?: (if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) predefined(type) else null)
            when {
                effect != null && Build.VERSION.SDK_INT >= 33 ->
                    v.vibrate(effect, android.os.VibrationAttributes.createForUsage(android.os.VibrationAttributes.USAGE_TOUCH))
                // An effect only exists from Android 10, but say so: vibrate(VibrationEffect)
                // is missing on Android 7, and lint cannot see that the effect is null there.
                effect != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O -> v.vibrate(effect)
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.O -> v.vibrate(legacy(v, type))
                else -> {
                    @Suppress("DEPRECATION")
                    v.vibrate(if (light) 6L else 12L)
                }
            }
        }
    }

    // The primitives are the Composition constants, carried through a Triple, which lint cannot follow.
    @android.annotation.SuppressLint("WrongConstant")
    @androidx.annotation.RequiresApi(Build.VERSION_CODES.R)
    private fun composed(v: Vibrator, type: HapticFeedbackType): VibrationEffect? {
        val click = VibrationEffect.Composition.PRIMITIVE_CLICK
        val tick = VibrationEffect.Composition.PRIMITIVE_TICK
        val rise = VibrationEffect.Composition.PRIMITIVE_SLOW_RISE
        // (primitive, scale 0..1, delay before it in ms)
        val steps: List<Triple<Int, Float, Int>> = when (type) {
            HapticFeedbackType.Selection -> listOf(Triple(tick, 0.45f, 0))
            HapticFeedbackType.Light -> listOf(Triple(click, 0.4f, 0))
            HapticFeedbackType.Medium -> listOf(Triple(click, 0.7f, 0))
            HapticFeedbackType.Heavy -> listOf(Triple(click, 1.0f, 0))
            HapticFeedbackType.Success -> listOf(Triple(click, 0.5f, 0), Triple(click, 0.85f, 80))
            HapticFeedbackType.Warning -> listOf(Triple(click, 0.8f, 0), Triple(click, 0.45f, 90))
            HapticFeedbackType.Error -> listOf(Triple(click, 0.8f, 0), Triple(click, 0.8f, 70), Triple(click, 0.5f, 70))
            HapticFeedbackType.CelestialResonance -> listOf(Triple(rise, 0.45f, 0), Triple(click, 0.75f, 0))
            HapticFeedbackType.HarmonicPulse -> listOf(Triple(tick, 0.5f, 0), Triple(click, 0.6f, 60))
        }
        val ids = steps.map { it.first }.distinct().toIntArray()
        if (!v.areAllPrimitivesSupported(*ids)) return null
        val c = VibrationEffect.startComposition()
        steps.forEach { (id, scale, delay) -> c.addPrimitive(id, scale, delay) }
        return c.compose()
    }

    @androidx.annotation.RequiresApi(Build.VERSION_CODES.Q)
    private fun predefined(type: HapticFeedbackType): VibrationEffect = VibrationEffect.createPredefined(
        when (type) {
            HapticFeedbackType.Selection -> VibrationEffect.EFFECT_TICK
            HapticFeedbackType.Light, HapticFeedbackType.Medium, HapticFeedbackType.HarmonicPulse -> VibrationEffect.EFFECT_CLICK
            HapticFeedbackType.Heavy, HapticFeedbackType.Error -> VibrationEffect.EFFECT_HEAVY_CLICK
            HapticFeedbackType.Success, HapticFeedbackType.Warning, HapticFeedbackType.CelestialResonance -> VibrationEffect.EFFECT_DOUBLE_CLICK
        },
    )

    @androidx.annotation.RequiresApi(Build.VERSION_CODES.O)
    private fun legacy(v: Vibrator, type: HapticFeedbackType): VibrationEffect {
        val amp = if (v.hasAmplitudeControl()) when (type) {
            HapticFeedbackType.Selection, HapticFeedbackType.Light -> 60
            HapticFeedbackType.Medium, HapticFeedbackType.HarmonicPulse -> 110
            else -> 170
        } else VibrationEffect.DEFAULT_AMPLITUDE
        val ms = when (type) {
            HapticFeedbackType.Selection, HapticFeedbackType.Light -> 6L
            HapticFeedbackType.Medium, HapticFeedbackType.HarmonicPulse -> 10L
            else -> 16L
        }
        return VibrationEffect.createOneShot(ms, amp)
    }
}

@Composable
fun rememberHapticFeedback(): CosmicHapticManager {
    val context = LocalContext.current
    return remember(context) { CosmicHapticManager(context) }
}
